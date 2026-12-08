package com.kape.obfuscator.domain

import com.kape.obfuscator.presenter.ObfuscatorAPI
import com.kape.obfuscator.presenter.ObfuscatorProcessEventHandler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class ObfuscatorProcessTest {
    // A null result keeps the callback so the test can report back later, as the real obfuscator does.
    private class FakeObfuscatorAPI(
        private val result: Result<Unit>?,
    ) : ObfuscatorAPI {
        var params: List<String>? = null
        var handler: ObfuscatorProcessEventHandler? = null
        var stopCalls = 0
        var pendingCallback: ((Result<Unit>) -> Unit)? = null

        override fun start(
            commandLineParams: List<String>,
            obfuscatorProcessEventHandler: ObfuscatorProcessEventHandler,
            callback: (Result<Unit>) -> Unit,
        ) {
            params = commandLineParams
            handler = obfuscatorProcessEventHandler
            respond(callback)
        }

        override fun stop(callback: (Result<Unit>) -> Unit) {
            stopCalls++
            respond(callback)
        }

        private fun respond(callback: (Result<Unit>) -> Unit) {
            if (result == null) pendingCallback = callback else callback(result)
        }
    }

    private val server =
        ObfuscatorProcessInformation(
            serverIp = "10.0.0.1",
            serverPort = "443",
            serverKey = "secret",
            serverEncryptMethod = "chacha20-ietf-poly1305",
        )

    @Test
    fun `start passes the server and local proxy to the obfuscator`() =
        runTest {
            val api = FakeObfuscatorAPI(Result.success(Unit))

            val result = StartObfuscatorProcess(api)(server) {}

            assertTrue(result.isSuccess)
            assertEquals(
                listOf(
                    "-vvv",
                    "--log-without-time",
                    "-s",
                    "10.0.0.1:443",
                    "-k",
                    "secret",
                    "-b",
                    "127.0.0.1:8383",
                    "-m",
                    "chacha20-ietf-poly1305",
                ),
                api.params,
            )
        }

    @Test
    fun `start returns the obfuscator failure`() =
        runTest {
            val error = IllegalStateException("boom")

            val result = StartObfuscatorProcess(FakeObfuscatorAPI(Result.failure(error)))(server) {}

            assertEquals(error, result.exceptionOrNull())
        }

    @Test
    fun `onStopped runs only when the process stops`() =
        runTest {
            val api = FakeObfuscatorAPI(Result.success(Unit))
            var stopped = 0

            StartObfuscatorProcess(api)(server) { stopped++ }
            assertEquals(0, stopped)

            val result = api.handler!!.processStopped()

            assertEquals(1, stopped)
            assertEquals(Result.success(Unit), result)
        }

    @Test
    fun `stop returns the obfuscator result`() =
        runTest {
            val error = IllegalStateException("boom")
            val api = FakeObfuscatorAPI(Result.failure(error))

            val result = StopObfuscatorProcess(api)()

            assertEquals(1, api.stopCalls)
            assertEquals(error, result.exceptionOrNull())
        }

    @Test
    fun `start waits until the obfuscator reports back`() =
        runTest {
            val api = FakeObfuscatorAPI(result = null)

            val start = async { StartObfuscatorProcess(api)(server) {} }
            runCurrent()
            assertFalse(start.isCompleted)

            api.pendingCallback!!(Result.success(Unit))

            assertEquals(Result.success(Unit), start.await())
        }

    @Test
    fun `stop waits until the obfuscator reports back`() =
        runTest {
            val api = FakeObfuscatorAPI(result = null)

            val stop = async { StopObfuscatorProcess(api)() }
            runCurrent()
            assertFalse(stop.isCompleted)

            api.pendingCallback!!(Result.success(Unit))

            assertEquals(Result.success(Unit), stop.await())
        }

    @Test
    fun `cancelling a pending start stops waiting for the obfuscator`() =
        runTest {
            val start = async { StartObfuscatorProcess(FakeObfuscatorAPI(result = null))(server) {} }
            runCurrent()

            start.cancel()
            runCurrent()

            assertTrue(start.isCancelled)
            assertTrue(start.isCompleted)
        }

    @Test
    fun `cancelling a pending stop stops waiting for the obfuscator`() =
        runTest {
            val stop = async { StopObfuscatorProcess(FakeObfuscatorAPI(result = null))() }
            runCurrent()

            stop.cancel()
            runCurrent()

            assertTrue(stop.isCancelled)
            assertTrue(stop.isCompleted)
        }
}