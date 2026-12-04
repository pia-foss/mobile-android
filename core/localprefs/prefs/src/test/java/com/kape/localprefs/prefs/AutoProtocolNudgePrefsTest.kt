package com.kape.localprefs.prefs

import com.kape.localprefs.PrefsTestBase
import com.kape.vpnconnect.data.AutoProtocolNudgeState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class AutoProtocolNudgePrefsTest : PrefsTestBase() {
    private val prefs by lazy { AutoProtocolNudgePrefs(context, scope, io) }

    @Test
    fun `state defaults to an empty nudge state`() =
        runTest {
            assertEquals(AutoProtocolNudgeState(), prefs.getStateNow())
        }

    @Test
    fun `stored state is read back and observed`() =
        runTest {
            val state = AutoProtocolNudgeState(listOf(1L), listOf(2L), 3, 4L, true)

            prefs.setState(state)

            assertEquals(state, prefs.getStateNow())
            assertEquals(state, prefs.state.awaitValue(state))
        }

    @Test
    fun `clear goes back to the default state`() =
        runTest {
            prefs.setState(AutoProtocolNudgeState(dismissCount = 1))

            prefs.clear()

            assertEquals(AutoProtocolNudgeState(), prefs.getStateNow())
        }
}