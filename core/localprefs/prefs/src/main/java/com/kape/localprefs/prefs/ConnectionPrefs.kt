package com.kape.localprefs.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kape.connection.model.AwgObfuscationSettings
import com.kape.connection.model.PortBindInformation
import com.kape.connection.model.QuickConnectServer
import com.kape.contracts.di.Qualifiers
import com.kape.data.NO_IP
import com.kape.data.vpnserver.VpnServer
import com.kape.localprefs.Prefs
import com.kape.localprefs.api.ConnectionStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Named
import org.koin.core.annotation.Singleton

private val QUICK_CONNECT = stringPreferencesKey("quick-connect-server-list")
private val CLIENT_IP = stringPreferencesKey("client-ip")
private val VPN_IP = stringPreferencesKey("vpn-ip")
private val PRE_SELECTED_VPN_SERVER = stringPreferencesKey("pre-selected-vpn-server")
private val LAST_SNOOZE_END_TIME = longPreferencesKey("last-snooze-end-time")
private val GATEWAY = stringPreferencesKey("gateway")
private val PORT_BINDING_INFO = stringPreferencesKey("port-binding-info")
private val DISCONNECTED_BY_USER = booleanPreferencesKey("disconnected-by-user")
private val PROXY_PORT = stringPreferencesKey("proxy-port")
private const val DEFAULT_PROXY_PORT_VALUE = "8080"
private val AWG_OBFUSCATION = stringPreferencesKey("awg-obfuscation")

@Singleton(binds = [ConnectionPrefs::class, ConnectionStore::class])
class ConnectionPrefs(
    context: Context,
    @Named(Qualifiers.APP_SCOPE) appScope: CoroutineScope,
    @Named(Qualifiers.IO_DISPATCHER) ioDispatcher: CoroutineDispatcher,
) : Prefs(context, "connection", appScope, ioDispatcher),
    ConnectionStore {
    override val quickConnectServers: StateFlow<List<QuickConnectServer>> =
        getQuickConnectServers().stateIn(
            scope,
            SharingStarted.WhileSubscribed(waitTime),
            emptyList(),
        )
    override val clientIp: StateFlow<String> =
        getClientIp().stateIn(scope, SharingStarted.WhileSubscribed(waitTime), NO_IP)
    override val vpnIp: StateFlow<String> =
        getVpnIp().stateIn(scope, SharingStarted.WhileSubscribed(waitTime), NO_IP)

    // Eagerly: MetaEndpointsProvider reads .value from synchronous KAPE library callbacks.
    override val selectedVpnServer: StateFlow<VpnServer?> =
        getSelectedVpnServer().stateIn(scope, SharingStarted.Eagerly, null)
    val lastSnoozeEndTime: StateFlow<Long> =
        getLastSnoozeEndTime().stateIn(scope, SharingStarted.WhileSubscribed(waitTime), 0L)
    override val gateway: StateFlow<String> =
        getGateway().stateIn(scope, SharingStarted.WhileSubscribed(waitTime), "")
    val portBindingInfo: StateFlow<PortBindInformation?> =
        getPortBindingInfo().stateIn(scope, SharingStarted.WhileSubscribed(waitTime), null)
    val isDisconnectedByUser: StateFlow<Boolean> =
        getDisconnectedByUser().stateIn(scope, SharingStarted.WhileSubscribed(waitTime), false)
    override val proxyPort: StateFlow<String> =
        getProxyPort().stateIn(
            scope,
            SharingStarted.WhileSubscribed(waitTime),
            DEFAULT_PROXY_PORT_VALUE,
        )
    val awgObfuscation: StateFlow<AwgObfuscationSettings?> =
        getAwgObfuscation().stateIn(scope, SharingStarted.WhileSubscribed(waitTime), null)

    override suspend fun addToQuickConnect(
        serverKey: String,
        isDip: Boolean,
    ) {
        dataStore.edit { prefs ->
            val list =
                prefs[QUICK_CONNECT]
                    ?.let { Json.decodeFromString<List<QuickConnectServer>>(it) }
                    ?.toMutableList() ?: mutableListOf()
            list
                .firstOrNull { it.serverKey == serverKey && it.isDip == isDip }
                ?.let { list.remove(it) }
            list.add(QuickConnectServer(serverKey, isDip))
            prefs[QUICK_CONNECT] = Json.encodeToString(list)
        }
    }

    suspend fun removeFromQuickConnect(serverKey: String) {
        dataStore.edit { prefs ->
            val list =
                prefs[QUICK_CONNECT]
                    ?.let { Json.decodeFromString<List<QuickConnectServer>>(it) }
                    ?.toMutableList() ?: mutableListOf()
            list.firstOrNull { it.serverKey == serverKey && it.isDip }?.let { list.remove(it) }
            prefs[QUICK_CONNECT] = Json.encodeToString(list)
        }
    }

    override suspend fun setClientIp(ip: String) {
        dataStore.edit { it[CLIENT_IP] = ip }
    }

    override suspend fun setVpnIp(vpnIp: String) {
        dataStore.edit { it[VPN_IP] = vpnIp }
    }

    override fun observeSelectedVpnServer(): Flow<VpnServer?> = getSelectedVpnServer()

    override suspend fun getSelectedVpnServerNow(): VpnServer? = getSelectedVpnServer().first()

    override suspend fun getGatewayNow(): String = getGateway().first()

    override suspend fun getPortBindingInfoNow(): PortBindInformation? = getPortBindingInfo().first()

    override suspend fun getClientIpNow(): String = getClientIp().first()

    override suspend fun isDisconnectedByUserNow(): Boolean = getDisconnectedByUser().first()

    override suspend fun getLastSnoozeEndTimeNow(): Long = getLastSnoozeEndTime().first()

    override suspend fun getAwgObfuscationNow(): AwgObfuscationSettings? = getAwgObfuscation().first()

    override suspend fun setSelectedVpnServer(server: VpnServer?) {
        dataStore.edit { it[PRE_SELECTED_VPN_SERVER] = Json.encodeToString(server) }
    }

    suspend fun setLastSnoozeEndTime(endTime: Long) {
        dataStore.edit { it[LAST_SNOOZE_END_TIME] = endTime }
    }

    override suspend fun setGateway(gateway: String) {
        dataStore.edit { it[GATEWAY] = gateway }
    }

    override suspend fun clearGateway() = setGateway("")

    override suspend fun setPortBindingInformation(info: PortBindInformation?) {
        dataStore.edit { it[PORT_BINDING_INFO] = Json.encodeToString(info) }
    }

    override suspend fun clearPortBindingInfo() = setPortBindingInformation(null)

    override suspend fun setDisconnectedByUser(byUser: Boolean) {
        dataStore.edit { it[DISCONNECTED_BY_USER] = byUser }
    }

    override suspend fun setProxyPort(port: String?) {
        dataStore.edit { prefs ->
            if (port != null) prefs[PROXY_PORT] = port else prefs.remove(PROXY_PORT)
        }
    }

    override suspend fun setAwgObfuscation(obfuscation: AwgObfuscationSettings?) {
        dataStore.edit { prefs ->
            if (obfuscation != null) prefs[AWG_OBFUSCATION] = Json.encodeToString(obfuscation) else prefs.remove(AWG_OBFUSCATION)
        }
    }

    private fun getQuickConnectServers(): Flow<List<QuickConnectServer>> =
        dataStore.data.map { prefs ->
            prefs[QUICK_CONNECT]?.let { Json.decodeFromString(it) } ?: emptyList()
        }

    private fun getClientIp(): Flow<String> = dataStore.data.map { it[CLIENT_IP] ?: NO_IP }

    private fun getVpnIp(): Flow<String> = dataStore.data.map { it[VPN_IP] ?: NO_IP }

    private fun getSelectedVpnServer(): Flow<VpnServer?> =
        dataStore.data.map { prefs ->
            prefs[PRE_SELECTED_VPN_SERVER]?.let { Json.decodeFromString(it) }
        }

    private fun getLastSnoozeEndTime(): Flow<Long> = dataStore.data.map { it[LAST_SNOOZE_END_TIME] ?: 0L }

    private fun getGateway(): Flow<String> = dataStore.data.map { it[GATEWAY] ?: "" }

    private fun getPortBindingInfo(): Flow<PortBindInformation?> =
        dataStore.data.map { prefs ->
            prefs[PORT_BINDING_INFO]?.let { Json.decodeFromString(it) }
        }

    private fun getDisconnectedByUser(): Flow<Boolean> = dataStore.data.map { it[DISCONNECTED_BY_USER] ?: false }

    private fun getProxyPort(): Flow<String> = dataStore.data.map { it[PROXY_PORT] ?: DEFAULT_PROXY_PORT_VALUE }

    private fun getAwgObfuscation(): Flow<AwgObfuscationSettings?> =
        dataStore.data.map { prefs ->
            prefs[AWG_OBFUSCATION]?.let { Json.decodeFromString(it) }
        }
}