package com.kape.portforwarding.data

import com.kape.connection.model.DecodedPayload
import com.kape.connection.model.PortBindInformation
import com.kape.data.portforwarding.PortForwardingStatus
import com.kape.data.vpnserver.VpnServer
import com.kape.data.vpnserver.VpnServer.ServerEndpointDetails
import com.kape.data.vpnserver.VpnServer.ServerGroup
import com.kape.localprefs.api.ConnectionStore
import com.kape.localprefs.api.SettingsStore
import com.kape.network.pinning.EndpointIdentity
import com.kape.portforwarding.domain.PortForwardingApi
import com.kape.settings.data.OpenVpnSettings
import com.kape.settings.data.Transport
import com.kape.settings.data.VpnProtocols
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

internal class PortForwardingManagerTest {
    private val api = FakeApi()
    private val connectionPrefs = mockk<ConnectionStore>()
    private val settingsPrefs = mockk<SettingsStore>()
    private val useCase = PortForwardingManager(api, connectionPrefs, settingsPrefs)

    private val server =
        VpnServer(
            name = "Germany",
            iso = "DE",
            dns = "de.example",
            latency = null,
            endpoints =
                mapOf(
                    ServerGroup.WIREGUARD to listOf(ServerEndpointDetails("10.0.0.1:1337", "wg-cn")),
                    ServerGroup.OPENVPN_UDP to listOf(ServerEndpointDetails("10.0.0.2", "ovpn-cn")),
                    ServerGroup.OPENVPN_TCP to listOf(ServerEndpointDetails("10.0.0.3", "tcp-cn")),
                ),
            key = "de",
            latitude = null,
            longitude = null,
            isGeo = false,
            isOffline = false,
            allowsPortForwarding = true,
            autoRegion = true,
            dipToken = null,
            dedicatedIp = null,
        )

    @BeforeEach
    fun setUp() {
        coEvery { connectionPrefs.getGatewayNow() } returns "10.1.0.1"
        coEvery { connectionPrefs.getSelectedVpnServerNow() } returns server
        coEvery { settingsPrefs.getSelectedProtocolNow() } returns VpnProtocols.WireGuard
    }

    @Test
    fun `requests and binds a new port, checking the gateway against the protocol's common names`() =
        runTest {
            coEvery { connectionPrefs.getPortBindingInfoNow() } returns null
            api.assignment = binding(port = 47000, expiresInDays = 60)
            coJustRun { connectionPrefs.setPortBindingInformation(any()) }

            useCase.bindPort("vpn-token")

            assertEquals(PortForwardingStatus.Success, useCase.portForwardingStatus.value)
            assertEquals("47000", useCase.port.value)
            assertEquals(listOf(EndpointIdentity("10.1.0.1", "wg-cn")), api.identitiesSeen.first())
            coVerify { connectionPrefs.setPortBindingInformation(api.assignment) }
        }

    @Test
    fun `re-binds a stored port with more than a week left, keeping the same port`() =
        runTest {
            coEvery { connectionPrefs.getPortBindingInfoNow() } returns binding(port = 46000, expiresInDays = 30)

            useCase.bindPort("vpn-token")

            assertEquals("46000", useCase.port.value)
            assertEquals(0, api.assignmentRequests)
        }

    @Test
    fun `replaces a stored port that expires within a week`() =
        runTest {
            coEvery { connectionPrefs.getPortBindingInfoNow() } returns binding(port = 46000, expiresInDays = 3)
            api.assignment = binding(port = 47000, expiresInDays = 60)
            coJustRun { connectionPrefs.setPortBindingInformation(any()) }

            useCase.bindPort("vpn-token")

            assertEquals("47000", useCase.port.value)
            assertEquals(1, api.assignmentRequests)
            coVerify { connectionPrefs.setPortBindingInformation(api.assignment) }
        }

    @Test
    fun `fails without a gateway`() =
        runTest {
            coEvery { connectionPrefs.getGatewayNow() } returns ""

            useCase.bindPort("vpn-token")

            assertEquals(PortForwardingStatus.Error, useCase.portForwardingStatus.value)
        }

    @Test
    fun `accepts any of the server's common names with Automatic`() =
        runTest {
            coEvery { settingsPrefs.getSelectedProtocolNow() } returns VpnProtocols.Automatic
            coEvery { connectionPrefs.getPortBindingInfoNow() } returns null
            api.assignment = binding(port = 47000, expiresInDays = 60)
            coJustRun { connectionPrefs.setPortBindingInformation(any()) }

            useCase.bindPort("vpn-token")

            assertEquals(
                setOf("wg-cn", "ovpn-cn", "tcp-cn"),
                api.identitiesSeen
                    .first()
                    .map { it.commonName }
                    .toSet(),
            )
        }

    @Test
    fun `reports Requesting while waiting for the gateway`() =
        runTest {
            coEvery { connectionPrefs.getPortBindingInfoNow() } returns null
            coJustRun { connectionPrefs.setPortBindingInformation(any()) }
            var statusDuringRequest: PortForwardingStatus? = null
            api.onRequest = { statusDuringRequest = useCase.portForwardingStatus.value }

            useCase.bindPort("vpn-token")

            assertEquals(PortForwardingStatus.Requesting, statusDuringRequest)
        }

    @Test
    fun `fails without a selected server`() =
        runTest {
            coEvery { connectionPrefs.getSelectedVpnServerNow() } returns null

            useCase.bindPort("vpn-token")

            assertEquals(PortForwardingStatus.Error, useCase.portForwardingStatus.value)
            assertEquals(0, api.assignmentRequests)
        }

    @Test
    fun `fails without a VPN token`() =
        runTest {
            useCase.bindPort("")

            assertEquals(PortForwardingStatus.Error, useCase.portForwardingStatus.value)
            assertEquals(0, api.assignmentRequests)
        }

    @Test
    fun `fails and clears the stored binding when the gateway assigns no port`() =
        runTest {
            coEvery { connectionPrefs.getPortBindingInfoNow() } returns null
            coJustRun { connectionPrefs.setPortBindingInformation(any()) }

            useCase.bindPort("vpn-token")

            assertEquals(PortForwardingStatus.Error, useCase.portForwardingStatus.value)
            assertEquals("", useCase.port.value)
            coVerify { connectionPrefs.setPortBindingInformation(null) }
        }

    @Test
    fun `fails when the gateway refuses to bind a new port`() =
        runTest {
            coEvery { connectionPrefs.getPortBindingInfoNow() } returns null
            api.assignment = binding(port = 47000, expiresInDays = 60)
            api.bound = false
            coJustRun { connectionPrefs.setPortBindingInformation(any()) }

            useCase.bindPort("vpn-token")

            assertEquals(PortForwardingStatus.Error, useCase.portForwardingStatus.value)
            assertEquals("", useCase.port.value)
        }

    @Test
    fun `fails when the gateway refuses to re-bind a stored port`() =
        runTest {
            coEvery { connectionPrefs.getPortBindingInfoNow() } returns binding(port = 46000, expiresInDays = 30)
            api.bound = false

            useCase.bindPort("vpn-token")

            assertEquals(PortForwardingStatus.Error, useCase.portForwardingStatus.value)
            assertEquals("", useCase.port.value)
        }

    @Test
    fun `replaces a stored port with exactly a week left`() =
        runTest {
            // Just under 8 days, which counts as 7 whole days.
            coEvery { connectionPrefs.getPortBindingInfoNow() } returns binding(port = 46000, expiresInDays = 8)
            api.assignment = binding(port = 47000, expiresInDays = 60)
            coJustRun { connectionPrefs.setPortBindingInformation(any()) }

            useCase.bindPort("vpn-token")

            assertEquals("47000", useCase.port.value)
            assertEquals(1, api.assignmentRequests)
        }

    @Test
    fun `checks the gateway against the UDP common names with OpenVPN over UDP`() =
        runTest {
            assertEquals(listOf("ovpn-cn"), commonNamesFor(Transport.UDP))
        }

    @Test
    fun `checks the gateway against the TCP common names with OpenVPN over TCP`() =
        runTest {
            assertEquals(listOf("tcp-cn"), commonNamesFor(Transport.TCP))
        }

    @Test
    fun `clearing resets the status and port`() =
        runTest {
            coEvery { connectionPrefs.getPortBindingInfoNow() } returns binding(port = 46000, expiresInDays = 30)
            useCase.bindPort("vpn-token")

            useCase.clearBindPort()

            assertEquals(PortForwardingStatus.NoPortForwarding, useCase.portForwardingStatus.value)
            assertEquals("", useCase.port.value)
        }

    @Test
    fun `replaces a stored port whose expiry date cannot be read`() =
        runTest {
            coEvery { connectionPrefs.getPortBindingInfoNow() } returns binding(port = 46000, expirationDate = "not-a-date")
            api.assignment = binding(port = 47000, expiresInDays = 60)
            coJustRun { connectionPrefs.setPortBindingInformation(any()) }

            useCase.bindPort("vpn-token")

            assertEquals(PortForwardingStatus.Success, useCase.portForwardingStatus.value)
            assertEquals("47000", useCase.port.value)
            assertEquals(1, api.assignmentRequests)
        }

    private suspend fun commonNamesFor(transport: Transport): List<String> {
        coEvery { settingsPrefs.getSelectedProtocolNow() } returns VpnProtocols.OpenVPN
        coEvery { settingsPrefs.getOpenVpnSettingsNow() } returns OpenVpnSettings(transport = transport)
        coEvery { connectionPrefs.getPortBindingInfoNow() } returns null
        api.assignment = binding(port = 47000, expiresInDays = 60)
        coJustRun { connectionPrefs.setPortBindingInformation(any()) }

        useCase.bindPort("vpn-token")

        assertTrue(api.identitiesSeen.isNotEmpty())
        return api.identitiesSeen.first().map { it.commonName }
    }

    private fun binding(
        port: Int,
        expiresInDays: Long = 0,
        expirationDate: String =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                .format(Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(expiresInDays))),
    ): PortBindInformation {
        val decoded = DecodedPayload(port, "token-$port", expirationDate)
        return mockk {
            every { status } returns "OK"
            every { payload } returns "payload-$port"
            every { signature } returns "signature"
            every { decodedPayload } returns decoded
        }
    }
}

// Suspends like a real network call, so the manager's code resuming after the gateway answers is exercised too.
private class FakeApi : PortForwardingApi {
    var assignment: PortBindInformation? = null
    var bound = true
    var onRequest: () -> Unit = {}
    var assignmentRequests = 0
    val identitiesSeen = mutableListOf<List<EndpointIdentity>>()

    override suspend fun getPayloadAndSignature(
        vpnToken: String,
        gatewayIdentities: List<EndpointIdentity>,
    ): PortBindInformation? {
        yield()
        assignmentRequests++
        onRequest()
        identitiesSeen += gatewayIdentities
        return assignment
    }

    override suspend fun bindPort(
        token: String,
        payload: String,
        signature: String,
        gatewayIdentities: List<EndpointIdentity>,
    ): Boolean {
        yield()
        identitiesSeen += gatewayIdentities
        return bound
    }
}