package com.kape.vpnconnect.platformsdk

import com.kape.localprefs.api.ConnectionStore
import com.kape.localprefs.api.SettingsStore
import com.kape.portforwarding.data.PortForwardingManager
import com.kape.vpnconnect.domain.ConnectionDataSource
import kotlinx.coroutines.flow.first
import org.koin.core.annotation.Factory

@Factory
class HandleVpnConnectedUseCase(
    private val connectionStore: ConnectionStore,
    private val settingsStore: SettingsStore,
    private val portForwardingManager: PortForwardingManager,
    private val connectionSource: ConnectionDataSource,
) {
    // The WireGuard authenticators save the gateway before connecting; otherwise the session reports it.
    suspend operator fun invoke(sessionGateway: String?) {
        if (connectionStore.getGatewayNow().isEmpty()) {
            connectionStore.setGateway(sessionGateway ?: "")
        }
        connectionStore.gateway.first { it.isNotEmpty() }
        if (!settingsStore.isPortForwardingEnabledNow()) return
        portForwardingManager.bindPort(connectionSource.getVpnToken())
        connectionSource.startPortForwarding()
    }
}