package com.kape.localprefs.prefs

import com.kape.connection.model.AwgObfuscationSettings
import com.kape.connection.model.QuickConnectServer
import com.kape.data.NO_IP
import com.kape.data.vpnserver.VpnServer
import com.kape.localprefs.PrefsTestBase
import kotlinx.coroutines.flow.first
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

internal class ConnectionPrefsTest : PrefsTestBase() {
    private val prefs by lazy { ConnectionPrefs(context, scope, io) }

    private val server =
        VpnServer(
            name = "Germany",
            iso = "DE",
            dns = "dns",
            latency = null,
            endpoints = emptyMap(),
            key = "de",
            latitude = null,
            longitude = null,
            isGeo = false,
            isOffline = false,
            allowsPortForwarding = false,
            autoRegion = false,
            dipToken = null,
            dedicatedIp = null,
        )

    private val awg = AwgObfuscationSettings(1, 2, 3, 4, 5, 6, 7, 8, 9)

    @Test
    fun `values have their defaults`() =
        runTest {
            assertEquals(NO_IP, prefs.getClientIpNow())
            assertEquals(NO_IP, prefs.vpnIp.value)
            assertNull(prefs.getSelectedVpnServerNow())
            assertNull(prefs.observeSelectedVpnServer().first())
            assertEquals("", prefs.getGatewayNow())
            assertNull(prefs.getPortBindingInfoNow())
            assertFalse(prefs.isDisconnectedByUserNow())
            assertEquals(0L, prefs.getLastSnoozeEndTimeNow())
            assertNull(prefs.getAwgObfuscationNow())
            assertEquals("8080", prefs.proxyPort.value)
            assertEquals(emptyList<QuickConnectServer>(), prefs.quickConnectServers.value)
        }

    @Test
    fun `quick connect keeps the latest server last without duplicates`() =
        runTest {
            prefs.addToQuickConnect("de", false)
            prefs.addToQuickConnect("de", true)
            prefs.addToQuickConnect("fr", false)
            prefs.addToQuickConnect("de", false)

            val expected = listOf(QuickConnectServer("de", true), QuickConnectServer("fr", false), QuickConnectServer("de", false))
            assertEquals(expected, prefs.quickConnectServers.awaitValue(expected))
        }

    @Test
    fun `removing from quick connect only removes the dedicated ip entry`() =
        runTest {
            prefs.addToQuickConnect("de", false)
            prefs.addToQuickConnect("de", true)
            prefs.addToQuickConnect("fr", true)

            prefs.removeFromQuickConnect("de")

            val expected = listOf(QuickConnectServer("de", false), QuickConnectServer("fr", true))
            assertEquals(expected, prefs.quickConnectServers.awaitValue(expected))

            prefs.removeFromQuickConnect("it")
            assertEquals(expected, prefs.quickConnectServers.awaitValue(expected))
        }

    @Test
    fun `removing from an empty quick connect stores an empty list`() =
        runTest {
            prefs.removeFromQuickConnect("de")

            assertEquals(emptyList<QuickConnectServer>(), prefs.quickConnectServers.awaitValue(emptyList()))
        }

    @Test
    fun `ips are stored and observed`() =
        runTest {
            prefs.setClientIp("1.1.1.1")
            prefs.setVpnIp("2.2.2.2")

            assertEquals("1.1.1.1", prefs.getClientIpNow())
            assertEquals("1.1.1.1", prefs.clientIp.awaitValue("1.1.1.1"))
            assertEquals("2.2.2.2", prefs.vpnIp.awaitValue("2.2.2.2"))
        }

    @Test
    fun `selected server is stored, observed and cleared`() =
        runTest {
            prefs.setSelectedVpnServer(server)

            assertEquals(server, prefs.getSelectedVpnServerNow())
            assertEquals(server, prefs.selectedVpnServer.awaitValue(server))

            prefs.setSelectedVpnServer(null)

            assertNull(prefs.getSelectedVpnServerNow())
        }

    @Test
    fun `snooze end time is stored and observed`() =
        runTest {
            prefs.setLastSnoozeEndTime(42L)

            assertEquals(42L, prefs.getLastSnoozeEndTimeNow())
            assertEquals(42L, prefs.lastSnoozeEndTime.awaitValue(42L))
        }

    @Test
    fun `gateway is stored, observed and cleared`() =
        runTest {
            prefs.setGateway("10.0.0.1")

            assertEquals("10.0.0.1", prefs.getGatewayNow())
            assertEquals("10.0.0.1", prefs.gateway.awaitValue("10.0.0.1"))

            prefs.clearGateway()

            assertEquals("", prefs.getGatewayNow())
        }

    @Test
    fun `cleared port binding info is null`() =
        runTest {
            prefs.clearPortBindingInfo()

            assertNull(prefs.getPortBindingInfoNow())
            assertNull(prefs.portBindingInfo.value)
        }

    @Test
    fun `disconnected by user is stored and observed`() =
        runTest {
            prefs.setDisconnectedByUser(true)

            assertTrue(prefs.isDisconnectedByUserNow())
            assertTrue(prefs.isDisconnectedByUser.awaitValue(true))
        }

    @Test
    fun `proxy port is stored and removed`() =
        runTest {
            prefs.setProxyPort("1080")
            assertEquals("1080", prefs.proxyPort.awaitValue("1080"))

            prefs.setProxyPort(null)
            assertEquals("8080", prefs.proxyPort.awaitValue("8080"))
        }

    @Test
    fun `awg obfuscation is stored, observed and removed`() =
        runTest {
            prefs.setAwgObfuscation(awg)

            assertEquals(awg, prefs.getAwgObfuscationNow())
            assertEquals(awg, prefs.awgObfuscation.awaitValue(awg))

            prefs.setAwgObfuscation(null)

            assertNull(prefs.getAwgObfuscationNow())
        }
}