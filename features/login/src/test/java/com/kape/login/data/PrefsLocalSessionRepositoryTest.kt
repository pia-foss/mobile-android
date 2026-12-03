package com.kape.login.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kape.contracts.AppInfo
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
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

// Real DataStores in a temp folder. The JVM has no Android Keystore, so nothing reaches the disk and the stores
// work from memory, which is enough to see what logout leaves behind.
internal class PrefsLocalSessionRepositoryTest {
    @TempDir
    lateinit var dir: File

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val context by lazy {
        mockk<Context> {
            every { applicationContext } returns this
            every { filesDir } returns dir
        }
    }
    private val appInfo = mockk<AppInfo> { every { isFreshInstall } returns true }

    private val connection by lazy { ConnectionPrefs(context, scope, Dispatchers.IO) }
    private val csi by lazy { CsiPrefs(context, scope, Dispatchers.IO) }
    private val customization by lazy { CustomizationPrefs(context, scope, Dispatchers.IO) }
    private val dip by lazy { DipPrefs(context, scope, Dispatchers.IO) }
    private val networkManagement by lazy { NetworkManagementPrefs(context, scope, Dispatchers.IO) }
    private val shadowsocksRegion by lazy { ShadowsocksRegionPrefs(context, scope, Dispatchers.IO) }
    private val shortcut by lazy { ShortcutPrefs(context, scope, Dispatchers.IO) }
    private val vpnRegion by lazy { VpnRegionPrefs(context, scope, Dispatchers.IO) }
    private val settings by lazy { SettingsPrefs(context, appInfo, scope, Dispatchers.IO) }
    private val kpi by lazy { KpiPrefs(context, scope, Dispatchers.IO) }
    private val consent by lazy { ConsentPrefs(context, scope, Dispatchers.IO) }
    private val rating by lazy { RatingPrefs(context, scope, Dispatchers.IO) }
    private val autoProtocolNudge by lazy { AutoProtocolNudgePrefs(context, scope, Dispatchers.IO) }
    private var storeDataCleared = false

    // Consent is left out: logout removes only the consent decision, which has its own test.
    private val userStores by lazy {
        listOf(
            connection,
            csi,
            customization,
            dip,
            networkManagement,
            shadowsocksRegion,
            shortcut,
            vpnRegion,
            settings,
            kpi,
            rating,
            autoProtocolNudge,
        )
    }

    private val repository by lazy {
        PrefsLocalSessionRepository(
            connection,
            csi,
            customization,
            dip,
            networkManagement,
            shadowsocksRegion,
            shortcut,
            vpnRegion,
            settings,
            kpi,
            consent,
            rating,
            autoProtocolNudge,
        ) { storeDataCleared = true }
    }

    @AfterEach
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `logging out wipes every stored user setting and the store data`() =
        runBlocking {
            // Lets the settings backfill finish so it can't write after the wipe.
            settings.getSelectedProtocolNow()
            userStores.forEach { prefs -> prefs.dataStore.edit { it[USER_VALUE] = "user" } }

            repository.clear()

            userStores.forEach { prefs ->
                assertNull(prefs.dataStore.data.first()[USER_VALUE], "${prefs::class.simpleName} kept user data")
            }
            assertTrue(storeDataCleared)
        }

    @Test
    fun `logging out forgets the consent decision, so it is asked again`() =
        runBlocking {
            consent.setAllowSharing(true)

            repository.clear()

            assertFalse(consent.hasMadeConsentDecisionNow())
        }

    private companion object {
        val USER_VALUE = stringPreferencesKey("user-value")
    }
}