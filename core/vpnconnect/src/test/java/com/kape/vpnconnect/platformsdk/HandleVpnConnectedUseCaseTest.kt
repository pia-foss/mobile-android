package com.kape.vpnconnect.platformsdk

import com.kape.localprefs.api.ConnectionStore
import com.kape.localprefs.api.SettingsStore
import com.kape.portforwarding.data.PortForwardingManager
import com.kape.vpnconnect.domain.ConnectionDataSource
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HandleVpnConnectedUseCaseTest {
    private val savedGateway = MutableStateFlow("")
    private val connectionStore: ConnectionStore =
        mockk {
            every { gateway } returns savedGateway
            coEvery { getGatewayNow() } answers { savedGateway.value }
            coEvery { setGateway(any()) } answers { savedGateway.value = firstArg() }
        }
    private val settingsStore: SettingsStore = mockk { coEvery { isPortForwardingEnabledNow() } returns true }
    private val portForwardingManager: PortForwardingManager = mockk { coJustRun { bindPort(any()) } }
    private val connectionSource: ConnectionDataSource =
        mockk {
            coEvery { getVpnToken() } returns "token"
            coJustRun { startPortForwarding() }
        }
    private val useCase = HandleVpnConnectedUseCase(connectionStore, settingsStore, portForwardingManager, connectionSource)

    @Test
    fun `no saved gateway - saves the session's and starts port forwarding`() =
        runTest {
            useCase("10.0.0.1")

            coVerify { connectionStore.setGateway("10.0.0.1") }
            coVerifyOrder {
                portForwardingManager.bindPort("token")
                connectionSource.startPortForwarding()
            }
        }

    @Test
    fun `saved gateway - keeps it`() =
        runTest {
            savedGateway.value = "10.10.0.1"

            useCase("10.0.0.1")

            coVerify(exactly = 0) { connectionStore.setGateway(any()) }
            coVerify { portForwardingManager.bindPort("token") }
        }

    @Test
    fun `port forwarding disabled - only saves the gateway`() =
        runTest {
            coEvery { settingsStore.isPortForwardingEnabledNow() } returns false

            useCase("10.0.0.1")

            coVerify { connectionStore.setGateway("10.0.0.1") }
            coVerify(exactly = 0) { portForwardingManager.bindPort(any()) }
            coVerify(exactly = 0) { connectionSource.startPortForwarding() }
        }

    @Test
    fun `no gateway anywhere - waits for one before port forwarding`() =
        runTest {
            val job = launch { useCase(null) }
            runCurrent()

            coVerify { connectionStore.setGateway("") }
            coVerify(exactly = 0) { portForwardingManager.bindPort(any()) }

            savedGateway.value = "10.10.0.1"
            job.join()

            coVerify { portForwardingManager.bindPort("token") }
        }
}