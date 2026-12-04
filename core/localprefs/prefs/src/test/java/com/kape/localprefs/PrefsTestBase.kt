package com.kape.localprefs

import android.content.Context
import android.content.ContextWrapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.io.TempDir
import java.io.File

// A real DataStore in a temp folder. The JVM has no Android Keystore, so it works from memory only.
abstract class PrefsTestBase {
    @TempDir
    lateinit var dir: File

    protected val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    protected val io = Dispatchers.IO

    protected val context: Context by lazy {
        object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this

            override fun getFilesDir(): File = dir
        }
    }

    @AfterEach
    fun cancelScope() {
        scope.cancel()
    }

    protected fun runTest(block: suspend CoroutineScope.() -> Unit) = runBlocking { withTimeout(10_000, block) }

    // Fails with a timeout instead of hanging when the flow never reaches the value.
    protected suspend fun <T> Flow<T>.awaitValue(expected: T): T = withTimeout(5_000) { first { it == expected } }
}