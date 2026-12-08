package com.kape.vpnconnect.worker

import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters
import com.kape.portforwarding.data.PortForwardingManager
import com.kape.vpnconnect.domain.ConnectionDataSource
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.IOException

class PortForwardingWorkerTest {
    private val portForwardingManager: PortForwardingManager = mockk()
    private val connectionSource: ConnectionDataSource = mockk { coEvery { getVpnToken() } returns "token" }

    // The worker framework reads its parameters when it starts the work, which these tests skip.
    private val worker = PortForwardingWorker(mockk(), mockk<WorkerParameters>(relaxed = true), portForwardingManager, connectionSource)

    @Test
    fun `binds the port with the vpn token`() =
        runTest {
            coJustRun { portForwardingManager.bindPort(any()) }

            assertEquals(Result.success(), worker.doWork())
            coVerify { portForwardingManager.bindPort("token") }
        }

    @Test
    fun `network error - fails`() =
        runTest {
            coEvery { portForwardingManager.bindPort(any()) } throws IOException()

            assertEquals(Result.failure(), worker.doWork())
        }

    @Test
    fun `invalid state - fails`() =
        runTest {
            coEvery { portForwardingManager.bindPort(any()) } throws IllegalStateException()

            assertEquals(Result.failure(), worker.doWork())
        }
}