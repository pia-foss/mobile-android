package com.kape.localprefs.prefs

import com.kape.localprefs.PrefsTestBase
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

internal class ConsentPrefsTest : PrefsTestBase() {
    private val prefs by lazy { ConsentPrefs(context, scope, io) }

    @Test
    fun `no decision is made by default`() =
        runTest {
            assertFalse(prefs.hasMadeConsentDecisionNow())
            assertFalse(prefs.allowSharing.value)
        }

    @Test
    fun `denying sharing still counts as a decision`() =
        runTest {
            prefs.setAllowSharing(false)

            assertTrue(prefs.hasMadeConsentDecisionNow())
        }

    @Test
    fun `allowing sharing is observed`() =
        runTest {
            prefs.setAllowSharing(true)

            assertTrue(prefs.allowSharing.awaitValue(true))
        }

    @Test
    fun `clearing the consent removes the decision`() =
        runTest {
            prefs.setAllowSharing(true)
            prefs.allowSharing.awaitValue(true)

            prefs.clearAllowSharing()

            assertFalse(prefs.hasMadeConsentDecisionNow())
            assertFalse(prefs.allowSharing.awaitValue(false))
        }
}