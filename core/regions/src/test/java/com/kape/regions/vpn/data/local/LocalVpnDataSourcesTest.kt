package com.kape.regions.vpn.data.local

import com.kape.localprefs.api.ConnectionStore
import com.kape.localprefs.api.DipStore
import com.kape.regions.vpn.dedicatedIp
import com.kape.regions.vpn.vpnServer
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

internal class LocalVpnDataSourcesTest {
    @Test
    fun `observes the stored dedicated IPs`() {
        val dips = MutableStateFlow(listOf(dedicatedIp(regionKey = "de")))
        val store = mockk<DipStore> { every { dedicatedIps } returns dips }

        assertSame(dips, PrefsDedicatedIpDataSource(store).observeDedicatedIps())
    }

    @Test
    fun `reads the selected server`() {
        val server = vpnServer("de")
        val store = mockk<ConnectionStore> { every { selectedVpnServer } returns MutableStateFlow(server) }

        assertEquals(server, PrefsSelectedVpnServerDataSource(store).selectedServer())
    }
}