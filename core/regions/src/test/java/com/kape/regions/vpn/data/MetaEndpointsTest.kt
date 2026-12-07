package com.kape.regions.vpn.data

import com.kape.data.vpnserver.VpnServer
import com.kape.data.vpnserver.VpnServerInfo
import com.kape.regions.vpn.vpnServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.random.Random

internal class MetaEndpointsTest {
    private val random = Random(0)

    @Test
    fun `prefers the selected region, then the lowest latency`() {
        val servers =
            listOf(
                vpnServer("slow", latency = "300"),
                vpnServer("fast", latency = "20"),
                vpnServer("selected", latency = "500"),
            )

        val endpoints = selectMetaEndpoints(servers, selected = servers[2], random)

        assertEquals(listOf("meta-selected", "meta-fast"), endpoints.map { it.endpoint })
    }

    @Test
    fun `fills with random regions while no latencies are known`() {
        val servers = listOf(vpnServer("a"), vpnServer("b"), vpnServer("c"))

        val endpoints = selectMetaEndpoints(servers, selected = null, random)

        assertEquals(2, endpoints.size)
        assertEquals(2, endpoints.map { it.endpoint }.distinct().size)
    }

    @Test
    fun `ranks only regions with a positive numeric latency`() {
        val servers =
            listOf(
                vpnServer("zero", latency = "0"),
                vpnServer("broken", latency = "n/a"),
                vpnServer("slow", latency = "300"),
                vpnServer("fast", latency = "1"),
            )

        val endpoints = selectMetaEndpoints(servers, selected = null, random)

        assertEquals(listOf("meta-fast", "meta-slow"), endpoints.map { it.endpoint })
    }

    @Test
    fun `skips regions without a meta endpoint`() {
        val noMeta = vpnServer("nometa", latency = "1").let { it.copy(endpoints = it.endpoints - VpnServer.ServerGroup.META) }
        val servers = listOf(noMeta, vpnServer("ok", latency = "300"))

        val endpoints = selectMetaEndpoints(servers, selected = noMeta, random)

        assertEquals(listOf("meta-ok"), endpoints.map { it.endpoint })
    }

    @Test
    fun `the provider uses the stored servers with their latencies and the selected server`() {
        val store = VpnRegionStore()
        store.regions.value =
            VpnRegions(listOf(vpnServer("slow"), vpnServer("fast"), vpnServer("selected")), VpnServerInfo(), isBundled = false)
        store.latencies.value = mapOf("slow" to 300L, "fast" to 20L, "selected" to 500L)

        val endpoints = VpnMetaEndpointsProvider(store) { vpnServer("selected") }.metaEndpoints()

        assertEquals(listOf("meta-selected", "meta-fast"), endpoints.map { it.endpoint })
    }

    @Test
    fun `uses each region once and connects through a pinned certificate`() {
        val only = vpnServer("only", latency = "20")

        val endpoints = selectMetaEndpoints(listOf(only), selected = only, random)

        val endpoint = endpoints.single()
        assertEquals(true, endpoint.isProxy)
        assertEquals(true, endpoint.usePinnedCertificate)
        assertEquals("cn-only", endpoint.certificateCommonName)
    }
}