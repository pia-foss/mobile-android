package com.kape.localprefs.prefs

import com.kape.localprefs.PrefsTestBase
import kotlinx.coroutines.flow.StateFlow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class ShortcutPrefsTest : PrefsTestBase() {
    private val prefs by lazy { ShortcutPrefs(context, scope, io) }

    private val flows: List<StateFlow<Boolean>>
        get() = listOf(prefs.isShortcutConnectToVpn, prefs.isShortcutDisconnectVpn, prefs.isShortcutChangeServer, prefs.isShortcutSettings)

    private suspend fun awaitOnly(index: Int?) {
        flows.forEachIndexed { i, flow -> assertEquals(i == index, flow.awaitValue(i == index), "shortcut $i") }
    }

    @Test
    fun `no shortcut is set by default`() =
        runTest {
            awaitOnly(null)
        }

    @Test
    fun `each shortcut clears the others`() =
        runTest {
            prefs.setShortcutConnectToVpn(true)
            awaitOnly(0)

            prefs.setShortcutDisconnectVpn(true)
            awaitOnly(1)

            prefs.setShortcutChangeServer(true)
            awaitOnly(2)

            prefs.setShortcutSettings(true)
            awaitOnly(3)

            prefs.setShortcutConnectToVpn(true)
            awaitOnly(0)

            prefs.setShortcutChangeServer(true)
            awaitOnly(2)

            prefs.setShortcutDisconnectVpn(true)
            awaitOnly(1)

            prefs.setShortcutSettings(true)
            awaitOnly(3)
        }

    @Test
    fun `turning a shortcut off leaves the others alone`() =
        runTest {
            prefs.setShortcutSettings(true)
            awaitOnly(3)

            prefs.setShortcutConnectToVpn(false)
            prefs.setShortcutDisconnectVpn(false)
            prefs.setShortcutChangeServer(false)
            awaitOnly(3)

            prefs.setShortcutConnectToVpn(true)
            awaitOnly(0)
            prefs.setShortcutSettings(false)
            awaitOnly(0)
        }
}