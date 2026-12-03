package com.kape.connection.domain.usecase

import com.kape.customization.data.Element
import com.kape.localprefs.api.CustomizationStore
import com.kape.localprefs.api.SettingsStore
import com.kape.localprefs.data.customization.ScreenElement
import com.kape.settings.data.ObfuscationOptions
import com.kape.settings.data.VpnProtocols
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class GetCustomizationElementsUseCaseTest {
    private val stored =
        listOf(
            ScreenElement(Element.Traffic, "traffic", isVisible = true),
            ScreenElement(Element.ShadowsocksRegionSelection, "shadowsocks"),
        )

    // Strict mocks: the StateFlows start from defaults, so only the ...Now() reads may be used.
    private val customizationPrefs = mockk<CustomizationStore> { coEvery { getElementsNow() } returns stored }

    private fun settings(protocol: VpnProtocols) =
        mockk<SettingsStore> {
            coEvery { isShadowsocksObfuscationEnabledNow() } returns true
            coEvery { getSelectedObfuscationOptionNow() } returns ObfuscationOptions.PIA
            coEvery { getSelectedProtocolNow() } returns protocol
        }

    @Test
    fun `returns the stored tiles`() =
        runTest {
            val elements = GetCustomizationElementsUseCase(customizationPrefs, settings(VpnProtocols.OpenVPN))()

            assertEquals(listOf("traffic", "shadowsocks"), elements.map { it.name })
            assertEquals(true, elements[0].shouldDisplayElement)
        }

    @Test
    fun `the shadowsocks tile follows the obfuscation and protocol settings`() =
        runTest {
            assertEquals(
                true,
                GetCustomizationElementsUseCase(customizationPrefs, settings(VpnProtocols.OpenVPN))()[1].shouldDisplayElement,
            )
            assertEquals(
                false,
                GetCustomizationElementsUseCase(customizationPrefs, settings(VpnProtocols.WireGuard))()[1].shouldDisplayElement,
            )
        }
}