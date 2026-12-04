package com.kape.connection.domain.usecase

import com.kape.localprefs.api.CustomizationStore
import com.kape.localprefs.api.SettingsStore
import com.kape.localprefs.data.customization.ScreenElement
import org.koin.core.annotation.Factory

@Factory
class GetCustomizationElementsUseCase(
    private val customizationPrefs: CustomizationStore,
    private val settingsPrefs: SettingsStore,
) {
    suspend operator fun invoke(): List<ScreenElement> =
        screenElements(
            customizationPrefs.getElementsNow(),
            isShadowsocksAvailable(
                settingsPrefs.isShadowsocksObfuscationEnabledNow(),
                settingsPrefs.getSelectedObfuscationOptionNow(),
                settingsPrefs.getSelectedProtocolNow(),
            ),
        ).customization
}