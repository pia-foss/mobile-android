package com.kape.regions.vpn.data.local

import com.kape.data.vpnserver.VpnServer
import com.kape.localprefs.api.ConnectionStore
import com.kape.localprefs.api.DipStore
import com.privateinternetaccess.account.model.response.DedicatedIPInformationResponse.DedicatedIPInformation
import kotlinx.coroutines.flow.Flow
import org.koin.core.annotation.Singleton

internal fun interface DedicatedIpDataSource {
    fun observeDedicatedIps(): Flow<List<DedicatedIPInformation>>
}

@Singleton(binds = [DedicatedIpDataSource::class])
internal class PrefsDedicatedIpDataSource(
    private val dipStore: DipStore,
) : DedicatedIpDataSource {
    override fun observeDedicatedIps(): Flow<List<DedicatedIPInformation>> = dipStore.dedicatedIps
}

internal fun interface SelectedVpnServerDataSource {
    fun selectedServer(): VpnServer?
}

@Singleton(binds = [SelectedVpnServerDataSource::class])
internal class PrefsSelectedVpnServerDataSource(
    private val connectionStore: ConnectionStore,
) : SelectedVpnServerDataSource {
    override fun selectedServer(): VpnServer? = connectionStore.selectedVpnServer.value
}