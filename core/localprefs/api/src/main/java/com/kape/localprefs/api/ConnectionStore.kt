package com.kape.localprefs.api

import com.kape.connection.model.AwgObfuscationSettings
import com.kape.connection.model.PortBindInformation
import com.kape.connection.model.QuickConnectServer
import com.kape.data.vpnserver.VpnServer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface ConnectionStore {
    suspend fun getLastSnoozeEndTimeNow(): Long

    suspend fun getSelectedVpnServerNow(): VpnServer?

    fun observeSelectedVpnServer(): Flow<VpnServer?>

    suspend fun getGatewayNow(): String

    suspend fun getPortBindingInfoNow(): PortBindInformation?

    suspend fun getClientIpNow(): String

    suspend fun isDisconnectedByUserNow(): Boolean

    suspend fun getAwgObfuscationNow(): AwgObfuscationSettings?

    val selectedVpnServer: StateFlow<VpnServer?>

    val clientIp: StateFlow<String>

    val vpnIp: StateFlow<String>

    val gateway: StateFlow<String>

    val proxyPort: StateFlow<String>

    val quickConnectServers: StateFlow<List<QuickConnectServer>>

    suspend fun setDisconnectedByUser(byUser: Boolean)

    suspend fun setProxyPort(port: String?)

    suspend fun setPortBindingInformation(info: PortBindInformation?)

    suspend fun clearPortBindingInfo()

    suspend fun addToQuickConnect(
        serverKey: String,
        isDip: Boolean,
    )

    suspend fun setClientIp(ip: String)

    suspend fun setVpnIp(vpnIp: String)

    suspend fun setSelectedVpnServer(server: VpnServer?)

    suspend fun setGateway(gateway: String)

    suspend fun clearGateway()

    suspend fun setAwgObfuscation(obfuscation: AwgObfuscationSettings?)
}