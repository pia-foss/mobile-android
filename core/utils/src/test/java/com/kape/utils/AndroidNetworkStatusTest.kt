package com.kape.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.slot
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

internal class AndroidNetworkStatusTest {
    private val wifi = mockk<Network>()
    private val mobile = mockk<Network>()
    private val callback = slot<ConnectivityManager.NetworkCallback>()
    private val connectivityManager =
        mockk<ConnectivityManager> {
            justRun { registerDefaultNetworkCallback(capture(callback)) }
        }

    private fun status(
        activeNetwork: Network?,
        activeCapabilities: NetworkCapabilities? = capabilities(hasInternet = true),
    ): AndroidNetworkStatus {
        every { connectivityManager.activeNetwork } returns activeNetwork
        every { connectivityManager.getNetworkCapabilities(any()) } returns activeCapabilities
        val context = mockk<Context> { every { getSystemService(ConnectivityManager::class.java) } returns connectivityManager }
        return AndroidNetworkStatus(context)
    }

    @Test
    fun `starts online only when the active network has internet`() {
        assertTrue(status(wifi).isOnline.value)
        assertFalse(status(wifi, activeCapabilities = capabilities(hasInternet = false)).isOnline.value)
        assertFalse(status(wifi, activeCapabilities = null).isOnline.value)
        assertFalse(status(activeNetwork = null).isOnline.value)
    }

    @Test
    fun `follows the internet capability of the default network`() {
        val status = status(activeNetwork = null)

        callback.captured.onCapabilitiesChanged(wifi, capabilities(hasInternet = true))
        assertTrue(status.isOnline.value)

        callback.captured.onCapabilitiesChanged(wifi, capabilities(hasInternet = false))
        assertFalse(status.isOnline.value)
    }

    @Test
    fun `losing the default network goes offline`() {
        val status = status(wifi)

        callback.captured.onLost(wifi)

        assertFalse(status.isOnline.value)
    }

    @Test
    fun `losing a network that is no longer the default stays online`() {
        val status = status(wifi)
        callback.captured.onCapabilitiesChanged(mobile, capabilities(hasInternet = true))

        callback.captured.onLost(wifi)

        assertTrue(status.isOnline.value)
    }

    private fun capabilities(hasInternet: Boolean) =
        mockk<NetworkCapabilities> { every { hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) } returns hasInternet }
}