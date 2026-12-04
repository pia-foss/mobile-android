package com.kape.localprefs.prefs

import com.kape.localprefs.PrefsTestBase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class CsiPrefsTest : PrefsTestBase() {
    private val prefs by lazy { CsiPrefs(context, scope, io) }

    @Test
    fun `values are empty by default`() =
        runTest {
            assertEquals("", prefs.getLastKnownExceptionNow())
            assertEquals("", prefs.getProtocolDebugLogsNow())
        }

    @Test
    fun `last known exception is stored and observed`() =
        runTest {
            prefs.setLastKnownException("boom")

            assertEquals("boom", prefs.getLastKnownExceptionNow())
            assertEquals("boom", prefs.lastKnownException.awaitValue("boom"))
            assertEquals("", prefs.getProtocolDebugLogsNow())
        }

    @Test
    fun `protocol debug logs are stored, observed and cleared`() =
        runTest {
            prefs.setProtocolDebugLogs("logs")

            assertEquals("logs", prefs.getProtocolDebugLogsNow())
            assertEquals("logs", prefs.protocolDebugLogs.awaitValue("logs"))
            assertEquals("", prefs.getLastKnownExceptionNow())

            prefs.clearProtocolDebugLogs()

            assertEquals("", prefs.getProtocolDebugLogsNow())
        }
}