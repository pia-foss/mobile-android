package com.kape.vpnlauncher

import com.kape.contracts.ConnectionManager
import com.kape.contracts.PermissionStatus
import com.kape.contracts.di.Qualifiers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.annotation.Named
import org.koin.core.annotation.Singleton

@Singleton
class VpnLauncher(
    private val permissionStatus: PermissionStatus,
    private val connectionManager: ConnectionManager,
    @Named(Qualifiers.APP_SCOPE) private val appScope: CoroutineScope,
) {
    fun launchVpn() {
        if (!permissionStatus.isVpnProfileInstalled()) return
        appScope.launch { connectionManager.connectToLastKnownOrOptimalServer() }
    }

    fun stopVpn() {
        appScope.launch { connectionManager.disconnect() }
    }
}