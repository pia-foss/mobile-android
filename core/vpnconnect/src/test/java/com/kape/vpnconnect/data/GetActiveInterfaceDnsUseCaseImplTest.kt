package com.kape.vpnconnect.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.net.InetAddress

class GetActiveInterfaceDnsUseCaseImplTest {
    private val network: Network = mockk()
    private val connectivityManager: ConnectivityManager = mockk { every { activeNetwork } returns network }
    private val context: Context = mockk { every { getSystemService(Context.CONNECTIVITY_SERVICE) } returns connectivityManager }
    private val useCase = GetActiveInterfaceDnsUseCaseImpl(context)

    @Test
    fun `returns the dns servers of the active network`() {
        val noAddress: InetAddress = mockk { every { hostAddress } returns null }
        val dnsServers = listOf(InetAddress.getByName("1.1.1.1"), noAddress, InetAddress.getByName("9.9.9.9"))
        every { connectivityManager.getLinkProperties(network) } returns
            mockk<LinkProperties> { every { this@mockk.dnsServers } returns dnsServers }

        assertEquals(listOf("1.1.1.1", "9.9.9.9"), useCase())
    }

    @Test
    fun `no link properties - no dns servers`() {
        every { connectivityManager.getLinkProperties(network) } returns null

        assertEquals(emptyList<String>(), useCase())
    }
}