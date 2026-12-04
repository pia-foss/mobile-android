package com.kape.localprefs.prefs

import com.kape.localprefs.PrefsTestBase
import com.kape.rating.data.RatingState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class RatingPrefsTest : PrefsTestBase() {
    private val prefs by lazy { RatingPrefs(context, scope, io) }

    @Test
    fun `rating is active with no count by default`() =
        runTest {
            assertEquals(RatingState(true, 0), prefs.getRatingStateNow())
        }

    @Test
    fun `stored rating state is read back and observed`() =
        runTest {
            val state = RatingState(false, 3, "2026-12-04")

            prefs.setRatingState(state)

            assertEquals(state, prefs.getRatingStateNow())
            assertEquals(state, prefs.ratingState.awaitValue(state))
        }
}