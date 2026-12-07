package com.kape.regions.shadowsocks.data.local

import com.kape.data.shadowsocksserver.ShadowsocksServer
import com.kape.localprefs.api.ShadowsocksRegionStore
import com.kape.regions.shadowsocks.server
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

internal class PrefsShadowsocksRegionLocalDataSourceTest {
    @ParameterizedTest
    @ValueSource(booleans = [false, true])
    fun `stores the servers and the selected server`(suspends: Boolean) =
        runTest {
            val dataSource = PrefsShadowsocksRegionLocalDataSource(FakeStore(suspends))
            val servers = listOf(server(host = "1.1.1.1"), server(host = "2.2.2.2"))

            dataSource.saveServers(servers)
            dataSource.saveSelectedServer(servers[1])

            assertEquals(servers, dataSource.observeServers().first())
            assertEquals(servers[1], dataSource.observeSelectedServer().first())
        }
}

private class FakeStore(
    private val suspends: Boolean,
) : ShadowsocksRegionStore {
    private val servers = MutableStateFlow<List<ShadowsocksServer>>(emptyList())
    private val selected = MutableStateFlow<ShadowsocksServer?>(null)

    override fun getShadowsocksServers(): Flow<List<ShadowsocksServer>> = servers

    override suspend fun setShadowsocksServers(shadowsocksServers: List<ShadowsocksServer>) {
        if (suspends) yield()
        servers.value = shadowsocksServers
    }

    override fun getSelectedShadowsocksServer(): Flow<ShadowsocksServer?> = selected

    override suspend fun setSelectShadowsocksServer(shadowsocksServer: ShadowsocksServer) {
        if (suspends) yield()
        selected.value = shadowsocksServer
    }

    override suspend fun addToFavorites(shadowsocksServerName: String) = Unit

    override fun isFavorite(shadowsocksServerName: String): Flow<Boolean> = MutableStateFlow(false)

    override fun observeFavorites(): Flow<List<String>> = MutableStateFlow(emptyList())

    override suspend fun removeFromFavorites(shadowsocksServerName: String) = Unit
}