package com.kape.localprefs.prefs

import com.kape.localprefs.PrefsTestBase
import com.kape.networkmanagement.data.NetworkBehavior
import com.kape.networkmanagement.data.NetworkItem
import com.kape.networkmanagement.data.NetworkType
import kotlinx.coroutines.flow.first
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

internal class NetworkManagementPrefsTest : PrefsTestBase() {
    private val prefs by lazy { NetworkManagementPrefs(context, scope, io) }

    private val home = NetworkItem("home", NetworkType.WifiCustom, NetworkBehavior.AlwaysConnect)
    private val mobile =
        NetworkItem("mobile", NetworkType.MobileData, NetworkBehavior.RetainState, isDefaultForMobile = true)

    @Test
    fun `there are no rules by default`() =
        runTest {
            assertEquals(emptyList<NetworkItem>(), prefs.getAllRulesNow())
            assertNull(prefs.getRuleForNetwork("home").first())
        }

    @Test
    fun `a rule for a network is a custom wifi rule`() =
        runTest {
            prefs.addRuleForNetwork("home", NetworkBehavior.AlwaysConnect)

            assertEquals(listOf(home), prefs.getAllRulesNow())
            assertEquals(listOf(home), prefs.allRules.awaitValue(listOf(home)))
        }

    @Test
    fun `default rules are added next to the others`() =
        runTest {
            prefs.addRuleForNetwork("home", NetworkBehavior.AlwaysConnect)

            prefs.addDefaultRule(mobile)

            assertEquals(setOf(home, mobile), prefs.getAllRulesNow().toSet())
        }

    @Test
    fun `the rule for a network is found by its name`() =
        runTest {
            prefs.addRuleForNetwork("home", NetworkBehavior.AlwaysConnect)
            prefs.addDefaultRule(mobile)

            assertEquals(mobile, prefs.getRuleForNetwork("mobile").first())
            assertEquals(home, prefs.getRuleForNetwork("home").first())
            assertNull(prefs.getRuleForNetwork("other").first())
        }

    @Test
    fun `removing a rule keeps the others`() =
        runTest {
            prefs.addRuleForNetwork("home", NetworkBehavior.AlwaysConnect)
            prefs.addDefaultRule(mobile)

            prefs.removeRuleForNetwork(home)

            assertEquals(listOf(mobile), prefs.getAllRulesNow())
        }

    @Test
    fun `removing a rule when there are none stores an empty list`() =
        runTest {
            prefs.removeRuleForNetwork(home)

            assertEquals(emptyList<NetworkItem>(), prefs.getAllRulesNow())
        }

    @Test
    fun `updating a rule replaces its behavior and keeps everything else`() =
        runTest {
            prefs.addDefaultRule(mobile)
            prefs.addRuleForNetwork("home", NetworkBehavior.AlwaysConnect)

            prefs.updateRuleForNetwork(mobile, NetworkBehavior.AlwaysDisconnect)

            assertEquals(
                setOf(home, mobile.copy(networkBehavior = NetworkBehavior.AlwaysDisconnect)),
                prefs.getAllRulesNow().toSet(),
            )
        }

    @Test
    fun `updating a rule that isn't stored adds it`() =
        runTest {
            val open = NetworkItem("open", NetworkType.WifiOpen, NetworkBehavior.RetainState, isDefaultForOpen = true)
            val secure = NetworkItem("secure", NetworkType.WifiSecure, NetworkBehavior.RetainState, isDefaultForSecure = true)

            prefs.updateRuleForNetwork(open, NetworkBehavior.AlwaysConnect)
            prefs.updateRuleForNetwork(secure, NetworkBehavior.AlwaysConnect)

            assertEquals(
                setOf(
                    open.copy(networkBehavior = NetworkBehavior.AlwaysConnect),
                    secure.copy(networkBehavior = NetworkBehavior.AlwaysConnect),
                ),
                prefs.getAllRulesNow().toSet(),
            )
        }
}