package com.kape.connection.domain.usecase

import com.kape.connection.vpnServer
import com.kape.contracts.ConnectionManager
import com.kape.contracts.SnoozeStatus
import com.kape.regions.vpn.domain.usecase.GetOptimalVpnServerUseCase
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class ConnectUseCaseTest {
    private val optimal = vpnServer("optimal")

    // disconnect() is left unstubbed, so a test that doesn't expect one fails if it happens.
    private val connectionManager =
        mockk<ConnectionManager> {
            every { isConnectionInProgress() } returns false
            coJustRun { connect(any(), any(), any(), any()) }
        }
    private val snooze = mockk<SnoozeStatus> { justRun { cancelSnooze() } }
    private val getOptimal = mockk<GetOptimalVpnServerUseCase> { coEvery { this@mockk() } returns optimal }

    @Test
    fun `connects to the given server after ending the snooze`() =
        runTest {
            val de = vpnServer("de")

            ConnectUseCase(connectionManager, snooze, getOptimal, backgroundScope)(de, onProtocolNotAvailable = {}).join()

            coVerifyOrder {
                snooze.cancelSnooze()
                connectionManager.connect(de, true, any(), any())
            }
        }

    @Test
    fun `without a server, or for the auto region, connects to the optimal one`() =
        runTest {
            val connect = ConnectUseCase(connectionManager, snooze, getOptimal, backgroundScope)

            connect(null, onProtocolNotAvailable = {}).join()
            connect(vpnServer("auto", hasEndpoints = false), onProtocolNotAvailable = {}).join()

            coVerify(exactly = 2) { connectionManager.connect(optimal, true, any(), any()) }
        }

    @Test
    fun `a connection still in progress is stopped first`() =
        runTest {
            every { connectionManager.isConnectionInProgress() } returns true
            coJustRun { connectionManager.disconnect() }
            val de = vpnServer("de")

            ConnectUseCase(connectionManager, snooze, getOptimal, backgroundScope)(de, onProtocolNotAvailable = {}).join()

            coVerifyOrder {
                connectionManager.disconnect()
                connectionManager.connect(de, true, any(), any())
            }
        }

    @Test
    fun `the caller's protocol-not-available callback is the one shown, and a non-manual connect stays non-manual`() =
        runTest {
            val showDialog = slot<() -> Unit>()
            coJustRun { connectionManager.connect(any(), any(), any(), capture(showDialog)) }
            var notAvailable = 0

            ConnectUseCase(
                connectionManager,
                snooze,
                getOptimal,
                backgroundScope,
            )(vpnServer("de"), isManual = false) { notAvailable++ }.join()
            showDialog.captured()

            assertEquals(1, notAvailable)
            coVerify { connectionManager.connect(any(), false, any(), any()) }
        }

    @Test
    fun `the stop callback disconnects`() =
        runTest {
            val stopCallback = slot<() -> Unit>()
            coJustRun { connectionManager.connect(any(), any(), capture(stopCallback), any()) }
            coJustRun { connectionManager.disconnect() }
            ConnectUseCase(connectionManager, snooze, getOptimal, backgroundScope)(vpnServer("de"), onProtocolNotAvailable = {}).join()
            coVerify(exactly = 0) { connectionManager.disconnect() }

            stopCallback.captured()
            runCurrent()

            coVerify(exactly = 1) { connectionManager.disconnect() }
        }
}