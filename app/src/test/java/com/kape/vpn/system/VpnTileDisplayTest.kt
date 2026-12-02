package com.kape.vpn.system

import android.service.quicksettings.Tile
import com.kape.ui.R
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class VpnTileDisplayTest {
    @Test
    fun `logged out, the tile is unavailable and asks to log in`() {
        assertEquals(TileDisplay(Tile.STATE_UNAVAILABLE, R.string.not_logged_in), VpnTile.LoggedOut.toTileDisplay())
    }

    @Test
    fun `disconnected, the tile is inactive and offers to connect`() {
        assertEquals(TileDisplay(Tile.STATE_INACTIVE, R.string.qs_title), VpnTile.Disconnected.toTileDisplay())
    }

    @Test
    fun `connected, the tile is active and names the server`() {
        assertEquals(
            TileDisplay(Tile.STATE_ACTIVE, R.string.qs_disconnect, serverName = "Germany"),
            VpnTile.Connected(serverName = "Germany").toTileDisplay(),
        )
    }

    @Test
    fun `connected without a server name, the tile uses the label without a location`() {
        assertEquals(TileDisplay(Tile.STATE_ACTIVE, R.string.qs_disconnect_nolocation), VpnTile.Connected(serverName = "").toTileDisplay())
    }
}