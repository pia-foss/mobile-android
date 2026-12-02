package com.kape.vpnconnect.data

import android.content.Context
import com.kape.contracts.ConnectionEvents
import com.kape.contracts.NetworkStatus
import com.kape.data.ConnectionStatus
import com.kape.data.NO_IP
import com.kape.data.portforwarding.PortForwardingStatus
import com.kape.localprefs.prefs.ConnectionPrefs
import com.kape.platformsdk.vpn.service.models.KapeVPNConnectionStatus
import com.kape.portforwarding.data.PortForwardingManager
import com.kape.vpnconnect.domain.ClientStateDataSource
import com.kape.vpnconnect.utils.NotificationHandler
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class ConnectionInfoProviderImplTest {
    private val context: Context = mockk { every { getString(any()) } returns "" }
    private val connectionPrefs: ConnectionPrefs =
        mockk {
            every { clientIp } returns MutableStateFlow(NO_IP)
            every { vpnIp } returns MutableStateFlow(NO_IP)
        }
    private val portForwarding: PortForwardingManager =
        mockk {
            every { portForwardingStatus } returns MutableStateFlow(PortForwardingStatus.NoPortForwarding)
            every { port } returns MutableStateFlow("")
        }
    private val networkStatus = FakeNetworkStatus()
    private val clientState = FakeClientStateDataSource()
    private val events = RecordingConnectionEvents()

    private lateinit var tracker: VpnStatusTracker

    private fun TestScope.createProvider(): ConnectionInfoProviderImpl {
        tracker =
            VpnStatusTracker(
                context,
                mockk<NotificationHandler> {
                    justRun { update(any()) }
                    justRun { cancel() }
                },
                backgroundScope,
            )
        return ConnectionInfoProviderImpl(tracker, clientState, connectionPrefs, portForwarding, networkStatus, events, backgroundScope)
    }

    // Collectors run on the app scope in production, so each step lets them catch up explicitly.
    private fun TestScope.status(status: KapeVPNConnectionStatus) {
        tracker.onSdkStatusChanged(status)
        runCurrent()
    }

    private fun TestScope.online(online: Boolean) {
        networkStatus.isOnline.value = online
        runCurrent()
    }

    private fun TestScope.startedProvider() = createProvider().also { runCurrent() }

    @Test
    fun `starting disconnected - fetches the public ip`() =
        runTest {
            startedProvider()

            assertEquals(1, clientState.publicIpRequests)
            assertEquals(0, clientState.vpnIpRequests)
        }

    @Test
    fun `connecting - cancels an in-flight public ip fetch`() =
        runTest {
            clientState.publicIpGate = CompletableDeferred()
            startedProvider()

            status(KapeVPNConnectionStatus.Connecting)

            assertEquals(1, clientState.cancelledPublicIpRequests)
        }

    @Test
    fun `connected - fetches the vpn ip`() =
        runTest {
            startedProvider()

            status(KapeVPNConnectionStatus.Connected)

            assertEquals(1, clientState.vpnIpRequests)
        }

    @Test
    fun `disconnected again after a connection - fetches the public ip again`() =
        runTest {
            startedProvider()

            status(KapeVPNConnectionStatus.Connected)
            status(KapeVPNConnectionStatus.Disconnected)

            assertEquals(2, clientState.publicIpRequests)
        }

    @Test
    fun `requestClientIp - while a fetch is in flight - does not start a second one`() =
        runTest {
            clientState.publicIpGate = CompletableDeferred()
            val provider = startedProvider()

            provider.requestClientIp()
            provider.requestClientIp()
            runCurrent()

            assertEquals(1, clientState.publicIpRequests)
        }

    @Test
    fun `requestClientIp - after the previous fetch finished - starts a new one`() =
        runTest {
            val provider = startedProvider()

            provider.requestClientIp()
            runCurrent()

            assertEquals(2, clientState.publicIpRequests)
        }

    @Test
    fun `back online while disconnected - refreshes the public ip`() =
        runTest {
            startedProvider()

            online(false)
            online(true)

            assertEquals(2, clientState.publicIpRequests)
        }

    @Test
    fun `back online while connected - does not refresh the public ip`() =
        runTest {
            startedProvider()
            status(KapeVPNConnectionStatus.Connected)

            online(false)
            online(true)

            assertEquals(1, clientState.publicIpRequests)
        }

    @Test
    fun `sdk status changes - are reported as kpi events with the current manual flag`() =
        runTest {
            val provider = startedProvider()
            provider.updateInfo(name = "Germany", iso = "de", isManual = true)

            status(KapeVPNConnectionStatus.Connecting)
            status(KapeVPNConnectionStatus.Connected)
            status(KapeVPNConnectionStatus.Reconnecting)
            status(KapeVPNConnectionStatus.Paused)
            provider.resetConnectionInfo()
            status(KapeVPNConnectionStatus.Disconnecting)
            status(KapeVPNConnectionStatus.Disconnected)

            assertEquals(
                listOf(
                    ConnectionStatus.DISCONNECTED to false,
                    ConnectionStatus.CONNECTING to true,
                    ConnectionStatus.CONNECTED to true,
                    ConnectionStatus.RECONNECTING to true,
                    ConnectionStatus.PAUSED to true,
                    ConnectionStatus.DISCONNECTING to false,
                    ConnectionStatus.DISCONNECTED to false,
                ),
                events.reported,
            )
        }

    @Test
    fun `no sdk status yet - reports the initial disconnected status`() =
        runTest {
            startedProvider()

            assertEquals(listOf(ConnectionStatus.DISCONNECTED to false), events.reported)
        }

    @Test
    fun `connection state helpers - reflect the tracked status`() =
        runTest {
            val provider = startedProvider()

            assertFalse(provider.isConnected())
            assertFalse(provider.isInConnectState())
            assertFalse(provider.shouldAllowDisconnect())

            status(KapeVPNConnectionStatus.Connecting)
            assertFalse(provider.isConnected())
            assertTrue(provider.isInConnectState())
            assertTrue(provider.shouldAllowDisconnect())

            status(KapeVPNConnectionStatus.Connected)
            assertTrue(provider.isConnected())
            assertTrue(provider.isInConnectState())

            status(KapeVPNConnectionStatus.Reconnecting)
            assertTrue(provider.isInConnectState())

            status(KapeVPNConnectionStatus.Paused)
            assertFalse(provider.isInConnectState())
            assertTrue(provider.shouldAllowDisconnect())

            status(KapeVPNConnectionStatus.Disconnecting)
            assertFalse(provider.shouldAllowDisconnect())
        }

    @Test
    fun `updateInfo and resetConnectionInfo - set and clear the server details`() =
        runTest {
            val provider = startedProvider()

            provider.updateInfo(name = "Germany", iso = "de", isManual = true)
            assertEquals("Germany", provider.name)
            assertEquals("de", provider.iso)
            assertTrue(provider.isManual)

            provider.resetConnectionInfo()
            assertEquals("", provider.name)
            assertEquals("", provider.iso)
            assertFalse(provider.isManual)
        }

    private class FakeNetworkStatus : NetworkStatus {
        override val isOnline = MutableStateFlow(true)
    }

    private class FakeClientStateDataSource : ClientStateDataSource {
        var publicIpGate: CompletableDeferred<Unit>? = null
        var publicIpRequests = 0
        var cancelledPublicIpRequests = 0
        var vpnIpRequests = 0

        override suspend fun getPublicIp(): String {
            publicIpRequests++
            try {
                publicIpGate?.await()
            } catch (e: CancellationException) {
                cancelledPublicIpRequests++
                throw e
            }
            return "1.2.3.4"
        }

        override suspend fun getVpnIp(): String {
            vpnIpRequests++
            return "10.0.0.1"
        }
    }

    private class RecordingConnectionEvents : ConnectionEvents {
        val reported = mutableListOf<Pair<ConnectionStatus, Boolean>>()

        override suspend fun connectionStatusChanged(
            status: ConnectionStatus,
            isManual: Boolean,
        ) {
            reported += status to isManual
        }
    }
}