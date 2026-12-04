package com.kape.localprefs.prefs

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kape.data.vpnserver.VpnServer
import com.kape.data.vpnserver.VpnServerOutdated
import com.kape.localprefs.PrefsTestBase
import com.kape.regions.data.ServerData
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

internal class VpnRegionPrefsTest : PrefsTestBase() {
    private val prefs by lazy { VpnRegionPrefs(context, scope, io) }

    private val server =
        VpnServer(
            name = "Germany",
            iso = "DE",
            dns = "dns",
            latency = "10",
            endpoints = mapOf(VpnServer.ServerGroup.WIREGUARD to listOf(VpnServer.ServerEndpointDetails("1.2.3.4", "cn", 1337))),
            key = "de",
            latitude = "1",
            longitude = "2",
            isGeo = false,
            isOffline = false,
            allowsPortForwarding = true,
            autoRegion = true,
            dipToken = null,
            dedicatedIp = null,
        )

    @Test
    fun `nothing is selected or favorite by default`() =
        runTest {
            assertEquals(null, prefs.selectedServer.value)
            assertFalse(prefs.needsVpnReconnect.value)
            assertEquals(emptyList<ServerData>(), prefs.favoriteVpnServers.value)
            assertFalse(prefs.isFavorite("Germany", false).first())
        }

    @Test
    fun `selecting a server stores it and asks for a reconnect`() =
        runTest {
            prefs.selectVpnServer(server)

            assertEquals(server, prefs.selectedServer.awaitValue(server))
            assertTrue(prefs.needsVpnReconnect.awaitValue(true))

            prefs.setVpnReconnect(false)

            assertFalse(prefs.needsVpnReconnect.awaitValue(false))
        }

    @Test
    fun `a server stored before auto regions existed is still read`() =
        runTest {
            val outdated =
                VpnServerOutdated(
                    server.name,
                    server.iso,
                    server.dns,
                    server.latency,
                    server.endpoints,
                    server.key,
                    server.latitude,
                    server.longitude,
                    server.isGeo,
                    server.isOffline,
                    server.allowsPortForwarding,
                    server.dipToken,
                    server.dedicatedIp,
                )
            prefs.dataStore.edit { it[stringPreferencesKey("selected-vpn-server")] = Json.encodeToString(outdated) }

            val selected = prefs.selectedServer.awaitValue(server)

            assertEquals(outdated.toVpnServer(), selected)
            assertFalse(selected!!.autoRegion)
        }

    @Test
    fun `favorites are added, observed and removed`() =
        runTest {
            val germany = ServerData("Germany", false)
            val dip = ServerData("Germany", true)

            prefs.addToFavorites(germany)
            prefs.addToFavorites(dip)

            assertEquals(listOf(germany, dip), prefs.favoriteVpnServers.awaitValue(listOf(germany, dip)))
            assertTrue(prefs.isFavorite("Germany", false).first())
            assertTrue(prefs.isFavorite(dip).first())
            assertFalse(prefs.isFavorite("France", false).first())

            prefs.removeFromFavorites(germany)

            assertEquals(listOf(dip), prefs.favoriteVpnServers.awaitValue(listOf(dip)))
            assertFalse(prefs.isFavorite(germany).first())
        }

    @Test
    fun `clear removes the selection and favorites`() =
        runTest {
            prefs.selectVpnServer(server)
            prefs.addToFavorites(ServerData("Germany", false))
            prefs.selectedServer.awaitValue(server)

            prefs.clear()

            assertEquals(null, prefs.selectedServer.awaitValue(null))
            assertEquals(emptyList<ServerData>(), prefs.favoriteVpnServers.awaitValue(emptyList()))
            assertFalse(prefs.needsVpnReconnect.awaitValue(false))
        }
}