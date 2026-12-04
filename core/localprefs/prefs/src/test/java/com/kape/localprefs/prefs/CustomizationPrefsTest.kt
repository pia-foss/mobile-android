package com.kape.localprefs.prefs

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kape.customization.data.Element
import com.kape.localprefs.PrefsTestBase
import com.kape.localprefs.data.customization.ScreenElement
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class CustomizationPrefsTest : PrefsTestBase() {
    private val prefs by lazy { CustomizationPrefs(context, scope, io) }

    private val defaults =
        listOf(
            ScreenElement(Element.VpnRegionSelection, "vpn-region-selection"),
            ScreenElement(Element.ShadowsocksRegionSelection, "shadowsocks-region-selection", shouldDisplayElement = false),
            ScreenElement(Element.IpInfo, "ip-info"),
            ScreenElement(Element.QuickConnect, "quick-connect"),
            ScreenElement(Element.QuickSettings, "quick-settings"),
            ScreenElement(Element.Snooze, "snooze"),
            ScreenElement(Element.Traffic, "traffic", isVisible = false),
            ScreenElement(Element.ConnectionInfo, "conection-info", isVisible = false),
        )

    @Test
    fun `elements default to the built-in order`() =
        runTest {
            assertEquals(defaults, prefs.getElementsNow())
            assertEquals(defaults, prefs.elements.value)
        }

    @Test
    fun `stored elements are read back and observed`() =
        runTest {
            val elements = listOf(ScreenElement(Element.Snooze, "snooze", isLocked = true))

            prefs.setElements(elements)

            assertEquals(elements, prefs.getElementsNow())
            assertEquals(elements, prefs.elements.awaitValue(elements))
        }

    @Suppress("DEPRECATION")
    @Test
    fun `legacy elements are used when no new ones are stored`() =
        runTest {
            val legacy = listOf(ScreenElement(Element.IpInfo, "ip-info"))

            prefs.setOrderedElements(legacy)

            assertEquals(legacy, prefs.getElementsNow())
        }

    @Suppress("DEPRECATION")
    @Test
    fun `new elements win over legacy ones`() =
        runTest {
            val elements = listOf(ScreenElement(Element.Snooze, "snooze"))
            prefs.setOrderedElements(listOf(ScreenElement(Element.IpInfo, "ip-info")))

            prefs.setElements(elements)

            assertEquals(elements, prefs.getElementsNow())
        }

    @Test
    fun `an empty legacy list falls back to the defaults`() =
        runTest {
            prefs.dataStore.edit { it[stringPreferencesKey("ordered-elements")] = "[]" }

            assertEquals(defaults, prefs.getElementsNow())
        }
}