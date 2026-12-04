package com.kape.localprefs.prefs

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.kape.dip.data.DedicatedIpSelectedCountry
import com.kape.dip.data.DedicatedIpSignupPlans
import com.kape.dip.data.DedicatedIpSupportedCountries
import com.kape.localprefs.PrefsTestBase
import com.privateinternetaccess.account.model.response.AndroidAddonsSubscriptionsInformation
import com.privateinternetaccess.account.model.response.DedicatedIPInformationResponse
import com.privateinternetaccess.account.model.response.DedicatedIPInformationResponse.DedicatedIPInformation
import com.privateinternetaccess.account.model.response.DipCountriesResponse
import kotlinx.coroutines.flow.first
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

internal class DipPrefsTest : PrefsTestBase() {
    private val prefs by lazy { DipPrefs(context, scope, io) }

    private fun dip(ip: String) =
        DedicatedIPInformation("de", ip, "dip-cn", emptyList(), null, "token-$ip", DedicatedIPInformationResponse.Status.active, false)

    private val plans =
        DedicatedIpSignupPlans(
            1L,
            AndroidAddonsSubscriptionsInformation(
                listOf(AndroidAddonsSubscriptionsInformation.AvailableProduct("dip_monthly", false, "monthly", "9.99")),
                "active",
            ),
        )
    private val countries =
        DedicatedIpSupportedCountries(
            2L,
            DipCountriesResponse(
                listOf(DipCountriesResponse.DedicatedIpCountriesAvailable("de", "Germany", emptyList(), listOf("Berlin"))),
            ),
        )
    private val country = DedicatedIpSelectedCountry("de", "Germany", "Berlin")

    @Test
    fun `values have their defaults`() =
        runTest {
            assertEquals(emptyList<DedicatedIPInformation>(), prefs.getDedicatedIpsNow())
            assertEquals(emptyList<Map<String, List<Int>>>(), prefs.dedicatedIpPorts.first())
            assertNull(prefs.getDedicatedIpSignupPlansNow())
            assertNull(prefs.getDedicatedIpSupportedCountriesNow())
            assertNull(prefs.getDedicatedIpSelectedCountryNow())
            assertFalse(prefs.observeHomeBannerVisible().first())
            assertEquals("", prefs.purchasedSignupDipToken.value)
            assertEquals("", prefs.selectedDipSignupProductId.value)
        }

    @Test
    fun `dedicated ips are added, observed and removed`() =
        runTest {
            prefs.addDedicatedIp(dip("1.1.1.1"))
            prefs.addDedicatedIp(dip("2.2.2.2"))

            assertEquals(setOf(dip("1.1.1.1"), dip("2.2.2.2")), prefs.getDedicatedIpsNow().toSet())
            assertEquals(listOf(emptyMap<String, List<Int>>(), emptyMap()), prefs.dedicatedIpPorts.first())

            prefs.removeDedicatedIp(dip("1.1.1.1"))

            assertEquals(listOf(dip("2.2.2.2")), prefs.dedicatedIps.awaitValue(listOf(dip("2.2.2.2"))))
        }

    @Test
    fun `removing a dedicated ip when there are none stores an empty list`() =
        runTest {
            prefs.removeDedicatedIp(dip("1.1.1.1"))

            assertEquals(emptyList<DedicatedIPInformation>(), prefs.getDedicatedIpsNow())
        }

    @Test
    fun `purchased token is stored, observed and removed`() =
        runTest {
            prefs.setPurchasedSignupDipToken("token")
            assertEquals("token", prefs.purchasedSignupDipToken.awaitValue("token"))

            prefs.removePurchasedSignupDipToken()
            assertEquals("", prefs.purchasedSignupDipToken.awaitValue(""))
        }

    @Test
    fun `home banner can be hidden`() =
        runTest {
            prefs.dataStore.edit { it[booleanPreferencesKey("dip-signup-home-banner-visible")] = true }
            assertTrue(prefs.dedicatedIpHomeBannerVisible.awaitValue(true))

            prefs.hideDedicatedIpHomeBanner()

            assertFalse(prefs.dedicatedIpHomeBannerVisible.awaitValue(false))
        }

    @Test
    fun `signup is only enabled for google when stored`() =
        runTest {
            assertFalse(prefs.isDipSignupEnabled(true).first())
            prefs.dataStore.edit { it[booleanPreferencesKey("dip-signup-enabled")] = true }

            assertTrue(prefs.isDipSignupEnabled(true).first())
            assertFalse(prefs.isDipSignupEnabled(false).first())
        }

    @Test
    fun `signup data is stored and observed`() =
        runTest {
            prefs.setDedicatedIpSignupPlans(plans)
            prefs.setDedicatedIpSupportedCountries(countries)
            prefs.setDedicatedIpSelectedCountry(country)
            prefs.setSelectedDipSignupProductId("dip_monthly")

            assertEquals(plans, prefs.getDedicatedIpSignupPlansNow())
            assertEquals(countries, prefs.getDedicatedIpSupportedCountriesNow())
            assertEquals(country, prefs.getDedicatedIpSelectedCountryNow())
            assertEquals(plans, prefs.dedicatedIpSignupPlans.awaitValue(plans))
            assertEquals(countries, prefs.dedicatedIpSupportedCountries.awaitValue(countries))
            assertEquals(country, prefs.dedicatedIpSelectedCountry.awaitValue(country))
            assertEquals("dip_monthly", prefs.selectedDipSignupProductId.awaitValue("dip_monthly"))
        }
}