package com.kape.localprefs.api

import com.kape.data.shadowsocksserver.ShadowsocksServer
import kotlinx.coroutines.flow.Flow

interface ShadowsocksRegionStore {
    suspend fun addToFavorites(shadowsocksServerName: String)

    fun isFavorite(shadowsocksServerName: String): Flow<Boolean>

    fun observeFavorites(): Flow<List<String>>

    suspend fun removeFromFavorites(shadowsocksServerName: String)

    fun getShadowsocksServers(): Flow<List<ShadowsocksServer>>

    suspend fun setShadowsocksServers(shadowsocksServers: List<ShadowsocksServer>)

    fun getSelectedShadowsocksServer(): Flow<ShadowsocksServer?>

    suspend fun setSelectShadowsocksServer(shadowsocksServer: ShadowsocksServer)
}