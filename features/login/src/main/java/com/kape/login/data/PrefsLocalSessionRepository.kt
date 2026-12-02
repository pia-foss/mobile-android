package com.kape.login.data

import com.kape.localprefs.prefs.AutoProtocolNudgePrefs
import com.kape.localprefs.prefs.ConnectionPrefs
import com.kape.localprefs.prefs.ConsentPrefs
import com.kape.localprefs.prefs.CsiPrefs
import com.kape.localprefs.prefs.CustomizationPrefs
import com.kape.localprefs.prefs.DipPrefs
import com.kape.localprefs.prefs.KpiPrefs
import com.kape.localprefs.prefs.NetworkManagementPrefs
import com.kape.localprefs.prefs.RatingPrefs
import com.kape.localprefs.prefs.SettingsPrefs
import com.kape.localprefs.prefs.ShadowsocksRegionPrefs
import com.kape.localprefs.prefs.ShortcutPrefs
import com.kape.localprefs.prefs.VpnRegionPrefs
import com.kape.login.domain.LocalSessionRepository
import com.kape.login.domain.StoreDataCleaner
import org.koin.core.annotation.Singleton

@Singleton(binds = [LocalSessionRepository::class])
internal class PrefsLocalSessionRepository(
    private val connectionPrefs: ConnectionPrefs,
    private val csiPrefs: CsiPrefs,
    private val customizationPrefs: CustomizationPrefs,
    private val dipPrefs: DipPrefs,
    private val networkManagementPrefs: NetworkManagementPrefs,
    private val shadowsocksRegionPrefs: ShadowsocksRegionPrefs,
    private val shortcutPrefs: ShortcutPrefs,
    private val vpnRegionPrefs: VpnRegionPrefs,
    private val settingsPrefs: SettingsPrefs,
    private val kpiPrefs: KpiPrefs,
    private val consentPrefs: ConsentPrefs,
    private val ratingPrefs: RatingPrefs,
    private val autoProtocolNudgePrefs: AutoProtocolNudgePrefs,
    private val storeData: StoreDataCleaner,
) : LocalSessionRepository {
    override suspend fun isAutomationEnabled(): Boolean = settingsPrefs.isAutomationEnabledNow()

    override suspend fun markDisconnectedByUser() = connectionPrefs.setDisconnectedByUser(true)

    override suspend fun clear() {
        connectionPrefs.clear()
        csiPrefs.clear()
        customizationPrefs.clear()
        dipPrefs.clear()
        networkManagementPrefs.clear()
        shadowsocksRegionPrefs.clear()
        shortcutPrefs.clear()
        vpnRegionPrefs.clear()
        settingsPrefs.clear()
        kpiPrefs.clear()
        consentPrefs.clearAllowSharing()
        ratingPrefs.clear()
        autoProtocolNudgePrefs.clear()
        storeData.clear()
    }
}