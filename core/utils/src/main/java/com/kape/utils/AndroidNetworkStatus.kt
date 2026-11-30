package com.kape.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.kape.contracts.NetworkStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.annotation.Singleton

@Singleton(binds = [NetworkStatus::class])
internal class AndroidNetworkStatus(
    context: Context,
) : NetworkStatus {
    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
    private var defaultNetwork: Network? = connectivityManager.activeNetwork
    private val online = MutableStateFlow(connectivityManager.hasInternet(defaultNetwork))
    override val isOnline: StateFlow<Boolean> = online.asStateFlow()

    init {
        connectivityManager.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(
                    network: Network,
                    capabilities: NetworkCapabilities,
                ) {
                    defaultNetwork = network
                    online.value = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }

                // A lost network that is no longer the default must not override the current one.
                override fun onLost(network: Network) {
                    if (network == defaultNetwork) online.value = false
                }
            },
        )
    }

    private fun ConnectivityManager.hasInternet(network: Network?): Boolean =
        network != null && getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}