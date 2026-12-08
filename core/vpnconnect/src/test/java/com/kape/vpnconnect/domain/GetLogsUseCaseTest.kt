package com.kape.vpnconnect.domain

import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class GetLogsUseCaseTest {
    @Test
    fun `returns the debug logs of the connection`() =
        runTest {
            val connectionSource: ConnectionDataSource = mockk { coEvery { getDebugLogs() } returns listOf("a", "b") }

            assertEquals(listOf("a", "b"), GetLogsUseCase(connectionSource).getDebugLogs())
        }
}