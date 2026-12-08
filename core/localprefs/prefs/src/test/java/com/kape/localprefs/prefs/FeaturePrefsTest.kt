package com.kape.localprefs.prefs

import com.kape.localprefs.PrefsTestBase
import kotlinx.coroutines.flow.first
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class FeaturePrefsTest : PrefsTestBase() {
    private val prefs by lazy { FeaturePrefs(context, scope, io) }

    @Test
    fun `there are no flags by default`() =
        runTest {
            assertEquals(emptyList<String>(), prefs.getFlags().first())
        }

    @Test
    fun `stored flags are read back`() =
        runTest {
            prefs.setFlags(listOf(SUPPORT_DIALOG_FEATURE_FLAG, "other"))

            assertEquals(listOf(SUPPORT_DIALOG_FEATURE_FLAG, "other"), prefs.getFlags().first())
        }
}