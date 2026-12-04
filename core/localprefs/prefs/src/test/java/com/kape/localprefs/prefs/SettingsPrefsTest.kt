package com.kape.localprefs.prefs

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kape.contracts.AppInfo
import com.kape.localprefs.PrefsTestBase
import com.kape.localprefs.data.settings.AutomaticSettings
import com.kape.settings.data.CustomDns
import com.kape.settings.data.CustomObfuscation
import com.kape.settings.data.DnsOptions
import com.kape.settings.data.ObfuscationOptions
import com.kape.settings.data.OpenVpnSettings
import com.kape.settings.data.VpnProtocols
import com.kape.settings.data.WireGuardSettings
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

internal class SettingsPrefsTest : PrefsTestBase() {
    private fun appInfo(isFreshInstall: Boolean) =
        object : AppInfo {
            override val buildFlavor = ""
            override val buildType = ""
            override val versionName = ""
            override val versionCode = 0
            override val isFreshInstall = isFreshInstall
        }

    private fun settings(isFreshInstall: Boolean = true) = SettingsPrefs(context, appInfo(isFreshInstall), scope, io)

    // A toggle: how to set it, its flow, and its one-off read when there is one.
    class Toggle(
        val name: String,
        val default: Boolean,
        val set: suspend SettingsPrefs.(Boolean) -> Unit,
        val flow: SettingsPrefs.() -> StateFlow<Boolean>,
        val now: (suspend SettingsPrefs.() -> Boolean)? = null,
    ) {
        override fun toString() = name
    }

    companion object {
        @JvmStatic
        fun toggles() =
            listOf(
                Toggle(
                    "launch on startup",
                    false,
                    { setEnableLaunchOnStartup(it) },
                    { isLaunchOnStartupEnabled },
                    { isLaunchOnBootEnabledNow() },
                ),
                Toggle(
                    "connect on launch",
                    false,
                    { setEnableConnectOnLaunch(it) },
                    { isConnectOnLaunchEnabled },
                    { isConnectOnLaunchEnabledNow() },
                ),
                Toggle(
                    "connect on app update",
                    false,
                    { setEnableConnectOnAppUpdate(it) },
                    { isConnectOnAppUpdateEnabled },
                    { isConnectOnAppUpdateEnabledNow() },
                ),
                Toggle("show geo servers", true, { setEnabledShowGeoLocatedServers(it) }, { isShowGeoLocatedServersEnabled }),
                Toggle(
                    "shadowsocks",
                    false,
                    { setShadowsocksObfuscationEnabled(it) },
                    { isShadowsocksObfuscationEnabled },
                    { isShadowsocksObfuscationEnabledNow() },
                ),
                Toggle(
                    "external proxy app",
                    false,
                    { setExternalProxyAppEnabled(it) },
                    { isExternalProxyAppEnabled },
                    { isExternalProxyAppEnabledNow() },
                ),
                Toggle("debug logging", false, { setDebugLoggingEnabled(it) }, { isDebugLoggingEnabled }),
                Toggle(
                    "port forwarding",
                    false,
                    { setEnablePortForwarding(it) },
                    { isPortForwardingEnabled },
                    { isPortForwardingEnabledNow() },
                ),
                Toggle(
                    "allow local traffic",
                    false,
                    { setAllowLocalTrafficEnabled(it) },
                    { isAllowLocalTrafficEnabled },
                    { isAllowLocalTrafficEnabledNow() },
                ),
                Toggle("automation", false, { setAutomationEnabled(it) }, { isAutomationEnabled }, { isAutomationEnabledNow() }),
                Toggle("mace", false, { setMaceEnabled(it) }, { isMaceEnabled }, { isMaceEnabledNow() }),
                Toggle("mock location", false, { setMockLocationEnabled(it) }, { isMockLocationEnabled }),
            ).map { Arguments.of(it) }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("toggles")
    fun `toggles have their default and keep what is set`(toggle: Toggle) =
        runTest {
            val settings = settings()
            toggle.now?.let { assertEquals(toggle.default, it(settings)) }
            assertEquals(toggle.default, toggle.flow(settings).value)

            for (value in listOf(!toggle.default, toggle.default)) {
                toggle.set(settings, value)

                toggle.now?.let { assertEquals(value, it(settings)) }
                assertEquals(value, toggle.flow(settings).awaitValue(value))
            }
        }

    @Test
    fun `values have their defaults`() =
        runTest {
            val settings = settings()

            assertEquals(VpnProtocols.Automatic, settings.getSelectedProtocolNow())
            assertEquals(WireGuardSettings(), settings.getWireGuardSettingsNow())
            assertEquals(OpenVpnSettings(), settings.getOpenVpnSettingsNow())
            assertEquals(AutomaticSettings(), settings.getAutoSettingsNow())
            assertEquals(DnsOptions.PIA, settings.getSelectedDnsOptionNow())
            assertEquals(CustomDns(), settings.getCustomDnsNow())
            assertEquals(ObfuscationOptions.PIA, settings.getSelectedObfuscationOptionNow())
            assertNull(settings.customObfuscation.value)
            assertEquals("", settings.getExternalProxyAppPackageNameNow())
            assertEquals(emptyList<String>(), settings.getVpnExcludedAppsNow())
        }

    @Test
    fun `selected protocol is stored and observed`() =
        runTest {
            val settings = settings()

            settings.setSelectedProtocol(VpnProtocols.OpenVPN)

            assertEquals(VpnProtocols.OpenVPN, settings.getSelectedProtocolNow())
            assertEquals(VpnProtocols.OpenVPN, settings.selectedProtocol.awaitValue(VpnProtocols.OpenVPN))
        }

    @Test
    fun `an upgraded install that never chose a protocol keeps WireGuard`() =
        runTest {
            assertEquals(VpnProtocols.WireGuard, settings(isFreshInstall = false).getSelectedProtocolNow())
        }

    @Test
    fun `an upgraded install keeps the protocol it chose`() =
        runTest {
            val first = settings(isFreshInstall = false)
            first.dataStore.edit { it[stringPreferencesKey("selected-protocol")] = Json.encodeToString(VpnProtocols.OpenVPN) }

            assertEquals(VpnProtocols.OpenVPN, first.getSelectedProtocolNow())
        }

    @Test
    fun `protocol settings are stored and observed`() =
        runTest {
            val settings = settings()
            val wireGuard = WireGuardSettings(port = "53", useSmallPackets = true)
            val openVpn = OpenVpnSettings().copy(useSmallPackets = true)
            val automatic = AutomaticSettings().copy(useSmallPackets = true)

            settings.setWireGuardSettings(wireGuard)
            settings.setOpenVpnSettings(openVpn)
            settings.setAutoSettings(automatic)

            assertEquals(wireGuard, settings.getWireGuardSettingsNow())
            assertEquals(openVpn, settings.getOpenVpnSettingsNow())
            assertEquals(automatic, settings.getAutoSettingsNow())
            assertEquals(wireGuard, settings.wireGuardSettings.awaitValue(wireGuard))
            assertEquals(openVpn, settings.openVpnSettings.awaitValue(openVpn))
            assertEquals(automatic, settings.autoSettings.awaitValue(automatic))
        }

    @Test
    fun `dns settings are stored and observed`() =
        runTest {
            val settings = settings()
            val dns = CustomDns("1.1.1.1", "8.8.8.8")

            settings.setSelectedDnsOption(DnsOptions.CUSTOM)
            settings.setCustomDns(dns)

            assertEquals(DnsOptions.CUSTOM, settings.getSelectedDnsOptionNow())
            assertEquals(dns, settings.getCustomDnsNow())
            assertEquals(DnsOptions.CUSTOM, settings.selectedDnsOption.awaitValue(DnsOptions.CUSTOM))
            assertEquals(dns, settings.customDns.awaitValue(dns))
        }

    @Test
    fun `obfuscation settings are stored and observed`() =
        runTest {
            val settings = settings()
            val obfuscation = CustomObfuscation("host", "443", "key", "cipher")

            settings.setSelectedObfuscationOption(ObfuscationOptions.CUSTOM)
            settings.setCustomObfuscation(obfuscation)
            settings.setExternalProxyAppPackageName("com.proxy")

            assertEquals(ObfuscationOptions.CUSTOM, settings.getSelectedObfuscationOptionNow())
            assertEquals(ObfuscationOptions.CUSTOM, settings.selectedObfuscationOption.awaitValue(ObfuscationOptions.CUSTOM))
            assertEquals(obfuscation, settings.customObfuscation.awaitValue(obfuscation))
            assertEquals("com.proxy", settings.getExternalProxyAppPackageNameNow())
            assertEquals("com.proxy", settings.externalProxyAppPackageName.awaitValue("com.proxy"))
        }

    @Test
    fun `excluded apps are stored and observed`() =
        runTest {
            val settings = settings()

            settings.setVpnExcludedApps(listOf("a", "b", "a"))

            assertEquals(listOf("a", "b"), settings.getVpnExcludedAppsNow())
            assertEquals(listOf("a", "b"), settings.vpnExcludedApps.awaitValue(listOf("a", "b")))
        }
}