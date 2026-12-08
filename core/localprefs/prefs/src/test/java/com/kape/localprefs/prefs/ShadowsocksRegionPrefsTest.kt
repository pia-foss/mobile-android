package com.kape.localprefs.prefs

import com.kape.data.shadowsocksserver.ShadowsocksServer
import com.kape.localprefs.PrefsTestBase
import kotlinx.coroutines.flow.first
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

internal class ShadowsocksRegionPrefsTest : PrefsTestBase() {
    private val prefs by lazy { ShadowsocksRegionPrefs(context, scope, io) }

    private val server = ShadowsocksServer("de", "Germany", "host", 443, "key", "cipher")
    private val other = ShadowsocksServer(region = "World", host = "other", port = 80, key = "k", cipher = "c")

    @Test
    fun `nothing is stored by default`() =
        runTest {
            assertNull(prefs.getSelectedShadowsocksServerNow())
            assertNull(prefs.getSelectedShadowsocksServer().first())
            assertEquals(emptyList<ShadowsocksServer>(), prefs.getShadowsocksServersNow())
            assertEquals(emptyList<String>(), prefs.observeFavorites().first())
            assertFalse(prefs.isFavorite("Germany").first())
        }

    @Test
    fun `selected server is read back`() =
        runTest {
            prefs.setSelectShadowsocksServer(server)

            assertEquals(server, prefs.getSelectedShadowsocksServerNow())
        }

    @Test
    fun `servers are read back and observed`() =
        runTest {
            prefs.setShadowsocksServers(listOf(server, other))

            assertEquals(listOf(server, other), prefs.getShadowsocksServersNow())
            assertEquals(listOf(server, other), prefs.getShadowsocksServers().first())
            assertEquals(listOf(server, other), prefs.shadowsocksServers.awaitValue(listOf(server, other)))
        }

    @Test
    fun `favorites are added and removed by name`() =
        runTest {
            prefs.addToFavorites("Germany")
            prefs.addToFavorites("World")

            assertEquals(listOf("Germany", "World"), prefs.observeFavorites().first())
            assertTrue(prefs.isFavorite("Germany").first())
            assertFalse(prefs.isFavorite("France").first())

            prefs.removeFromFavorites("Germany")

            assertEquals(listOf("World"), prefs.observeFavorites().first())
            assertFalse(prefs.isFavorite("Germany").first())
        }

    @Test
    fun `clear removes everything`() =
        runTest {
            prefs.setSelectShadowsocksServer(server)
            prefs.addToFavorites("Germany")

            prefs.clear()

            assertNull(prefs.getSelectedShadowsocksServerNow())
            assertEquals(emptyList<String>(), prefs.observeFavorites().first())
        }
}