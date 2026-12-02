package com.kape.vpn.shortcuts

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.kape.localprefs.prefs.ShortcutPrefs
import com.kape.vpn.MainActivity
import com.kape.vpn.R
import org.koin.core.annotation.Singleton
import com.kape.ui.R as UiR

@Singleton(binds = [AppShortcuts::class])
internal class AndroidAppShortcuts(
    private val context: Context,
) : AppShortcuts {
    override fun publish(isConnected: Boolean) {
        try {
            ShortcutManagerCompat.setDynamicShortcuts(context, appShortcuts(isConnected).map(::shortcut))
        } catch (_: IllegalStateException) {
            // Android rate-limits shortcut updates. The next update brings them back in line.
        }
    }

    private fun shortcut(spec: ShortcutSpec): ShortcutInfoCompat =
        ShortcutInfoCompat
            .Builder(context, spec.id)
            .setShortLabel(context.getString(spec.label))
            .setLongLabel(context.getString(spec.label))
            .setIcon(IconCompat.createWithResource(context, spec.icon))
            .setIntent(
                Intent(context, MainActivity::class.java).apply {
                    action = spec.action.intentAction
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                },
            ).build()
}

internal data class ShortcutSpec(
    val id: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    val action: ShortcutAction,
)

internal fun appShortcuts(isConnected: Boolean): List<ShortcutSpec> =
    listOf(
        if (isConnected) {
            ShortcutSpec(CONNECT_ID, UiR.string.qs_disconnect_nolocation, R.drawable.ic_protected, ShortcutAction.Disconnect)
        } else {
            ShortcutSpec(CONNECT_ID, UiR.string.qs_title, R.drawable.ic_protected, ShortcutAction.Connect)
        },
        ShortcutSpec(CHANGE_SERVER_ID, UiR.string.change_server, R.drawable.ic_drawer_region, ShortcutAction.ServerSelection),
        ShortcutSpec(SETTINGS_ID, UiR.string.settings, UiR.drawable.ic_settings, ShortcutAction.Settings),
    )

// Kept from mobile-android, so shortcuts users pinned keep working after updating.
private const val CONNECT_ID = "connecttovpn"
private const val CHANGE_SERVER_ID = "changeServer"
private const val SETTINGS_ID = "settings"

@Singleton(binds = [ShortcutRequestRepository::class])
internal class PrefsShortcutRequestRepository(
    private val prefs: ShortcutPrefs,
) : ShortcutRequestRepository {
    override suspend fun record(action: ShortcutAction) =
        when (action) {
            ShortcutAction.Connect -> prefs.setShortcutConnectToVpn(true)
            ShortcutAction.Disconnect -> prefs.setShortcutDisconnectVpn(true)
            ShortcutAction.ServerSelection -> prefs.setShortcutChangeServer(true)
            ShortcutAction.Settings -> prefs.setShortcutSettings(true)
        }
}