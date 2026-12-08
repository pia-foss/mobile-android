package com.kape.regions.shadowsocks.data.local

import com.kape.data.shadowsocksserver.ShadowsocksServer
import com.kape.localprefs.api.ShadowsocksRegionStore
import kotlinx.coroutines.flow.Flow
import org.koin.core.annotation.Singleton

internal interface ShadowsocksRegionLocalDataSource {
    fun observeServers(): Flow<List<ShadowsocksServer>>

    suspend fun saveServers(servers: List<ShadowsocksServer>)

    fun observeSelectedServer(): Flow<ShadowsocksServer?>

    suspend fun saveSelectedServer(server: ShadowsocksServer)
}

@Singleton(binds = [ShadowsocksRegionLocalDataSource::class])
internal class PrefsShadowsocksRegionLocalDataSource(
    private val store: ShadowsocksRegionStore,
) : ShadowsocksRegionLocalDataSource {
    override fun observeServers(): Flow<List<ShadowsocksServer>> = store.getShadowsocksServers()

    override suspend fun saveServers(servers: List<ShadowsocksServer>) = store.setShadowsocksServers(servers)

    override fun observeSelectedServer(): Flow<ShadowsocksServer?> = store.getSelectedShadowsocksServer()

    override suspend fun saveSelectedServer(server: ShadowsocksServer) = store.setSelectShadowsocksServer(server)
}