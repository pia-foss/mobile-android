package com.kape.localprefs.prefs

import android.content.Context
import android.content.ContextWrapper
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kape.contracts.AppInfo
import com.kape.settings.data.VpnProtocols
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

// A real DataStore in a temp folder. The JVM has no Android Keystore, so it works from memory only.
internal class SettingsPrefsClearTest {
    @TempDir
    lateinit var dir: File

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val context by lazy {
        object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this

            override fun getFilesDir(): File = dir
        }
    }

    private val upgradedInstall =
        object : AppInfo {
            override val buildFlavor = ""
            override val buildType = ""
            override val versionName = ""
            override val versionCode = 0
            override val isFreshInstall = false
        }

    @AfterEach
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `clearing on an upgraded install wipes the user settings and leaves the protocol on Automatic for the next start`() =
        runBlocking {
            val settings = SettingsPrefs(context, upgradedInstall, scope, Dispatchers.IO)
            settings.getSelectedProtocolNow()
            settings.setSelectedProtocol(VpnProtocols.WireGuard)
            settings.dataStore.edit { it[stringPreferencesKey("user-value")] = "user" }

            settings.clear()

            assertEquals(VpnProtocols.Automatic, settings.getSelectedProtocolNow())
            // Without the pin, the next start would backfill WireGuard for an upgraded install.
            assertEquals(preferencesOf(booleanPreferencesKey("protocol-default-pinned") to true), settings.dataStore.data.first())
        }
}