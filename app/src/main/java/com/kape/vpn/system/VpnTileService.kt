package com.kape.vpn.system

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.StringRes
import com.kape.contracts.ConnectionStatusSource
import com.kape.ui.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

open class VpnTileService :
    TileService(),
    KoinComponent {
    private val connectionStatus: ConnectionStatusSource by inject()
    private val getVpnTile: GetVpnTileUseCase by inject()
    private val toggleVpn: ToggleVpnFromTileUseCase by inject()

    private val scope = MainScope()
    private var listening: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        listening = scope.launch { connectionStatus.status.collect { updateTile() } }
    }

    override fun onStopListening() {
        listening?.cancel()
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val toggle = { scope.launch { toggleVpn() } }
        if (isLocked) unlockAndRun { toggle() } else toggle()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun updateTile() {
        val tile = qsTile ?: return
        val display = getVpnTile().toTileDisplay()
        tile.state = display.state
        tile.label = display.serverName?.let { getString(display.label, it) } ?: getString(display.label)
        tile.updateTile()
    }
}

internal data class TileDisplay(
    val state: Int,
    @param:StringRes val label: Int,
    val serverName: String? = null,
)

internal fun VpnTile.toTileDisplay(): TileDisplay =
    when (this) {
        VpnTile.LoggedOut -> TileDisplay(Tile.STATE_UNAVAILABLE, R.string.not_logged_in)
        VpnTile.Disconnected -> TileDisplay(Tile.STATE_INACTIVE, R.string.qs_title)
        is VpnTile.Connected ->
            if (serverName.isEmpty()) {
                TileDisplay(Tile.STATE_ACTIVE, R.string.qs_disconnect_nolocation)
            } else {
                TileDisplay(Tile.STATE_ACTIVE, R.string.qs_disconnect, serverName)
            }
    }