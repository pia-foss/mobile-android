package com.kape.vpn.shortcuts

import com.kape.localprefs.prefs.ShortcutPrefs
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import com.kape.ui.R as UiR

internal class AppShortcutsTest {
    @Test
    fun `while disconnected the first shortcut connects, while connected it disconnects`() {
        val disconnected = appShortcuts(isConnected = false).first()
        val connected = appShortcuts(isConnected = true).first()

        assertEquals(ShortcutAction.Connect, disconnected.action)
        assertEquals(UiR.string.qs_title, disconnected.label)
        assertEquals(ShortcutAction.Disconnect, connected.action)
        assertEquals(UiR.string.qs_disconnect_nolocation, connected.label)
    }

    @Test
    fun `shortcut ids never change, so shortcuts users pinned keep working`() {
        val expected = listOf("connecttovpn", "changeServer", "settings")

        assertEquals(expected, appShortcuts(isConnected = false).map { it.id })
        assertEquals(expected, appShortcuts(isConnected = true).map { it.id })
    }

    @Test
    fun `the other shortcuts open server selection and settings`() {
        assertEquals(
            listOf(ShortcutAction.ServerSelection, ShortcutAction.Settings),
            appShortcuts(isConnected = false).drop(1).map { it.action },
        )
    }

    @Test
    fun `each shortcut records its own request, and only that one`() =
        runTest {
            ShortcutAction.entries.forEach { action ->
                val prefs =
                    mockk<ShortcutPrefs> {
                        coJustRun { setShortcutConnectToVpn(true) }
                        coJustRun { setShortcutDisconnectVpn(true) }
                        coJustRun { setShortcutChangeServer(true) }
                        coJustRun { setShortcutSettings(true) }
                    }

                PrefsShortcutRequestRepository(prefs).record(action)

                coVerify(exactly = if (action == ShortcutAction.Connect) 1 else 0) { prefs.setShortcutConnectToVpn(true) }
                coVerify(exactly = if (action == ShortcutAction.Disconnect) 1 else 0) { prefs.setShortcutDisconnectVpn(true) }
                coVerify(exactly = if (action == ShortcutAction.ServerSelection) 1 else 0) { prefs.setShortcutChangeServer(true) }
                coVerify(exactly = if (action == ShortcutAction.Settings) 1 else 0) { prefs.setShortcutSettings(true) }
            }
        }
}