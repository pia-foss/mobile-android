package com.kape.localprefs.prefs

import com.kape.localprefs.PrefsTestBase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class KpiPrefsTest : PrefsTestBase() {
    private val prefs by lazy { KpiPrefs(context, scope, io) }

    @Test
    fun `active protocol is stored, observed and cleared`() =
        runTest {
            assertEquals("", prefs.activeProtocol.value)

            prefs.setActiveProtocol("WireGuard")
            assertEquals("WireGuard", prefs.activeProtocol.awaitValue("WireGuard"))

            prefs.clear()
            assertEquals("", prefs.activeProtocol.awaitValue(""))
        }
}