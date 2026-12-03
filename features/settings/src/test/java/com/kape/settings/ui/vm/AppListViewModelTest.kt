package com.kape.settings.ui.vm

import android.content.pm.ApplicationInfo
import com.kape.localprefs.api.SettingsStore
import com.kape.settings.domain.InstalledAppsSource
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class AppListViewModelTest {
    private val maps = mockk<ApplicationInfo>()
    private val mail = mockk<ApplicationInfo>()
    private val camera = mockk<ApplicationInfo>()
    private val labels = mapOf(maps to "Google Maps", mail to "Mail", camera to "Camera")

    private lateinit var viewModel: PerAppSettingsViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        val installedApps =
            mockk<InstalledAppsSource> {
                coEvery { load() } returns labels.keys.toList()
                every { label(any()) } answers { labels.getValue(firstArg()) }
            }
        viewModel =
            PerAppSettingsViewModel(
                excludedApps = mockk(),
                router = mockk(),
                reconnectPrompt = mockk(),
                prefs = mockk<SettingsStore> { every { vpnExcludedApps } returns MutableStateFlow(emptyList()) },
                installedApps = installedApps,
                connectionInfo = mockk(),
            )
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `search filters installed apps by label, ignoring case, and clearing it shows them all again`() =
        runTest {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.appList.collect {} }
            assertEquals(emptyList<ApplicationInfo>(), viewModel.appList.value)
            runCurrent()
            assertEquals(listOf(maps, mail, camera), viewModel.appList.value)

            viewModel.filterAppsByName("MA")
            runCurrent()
            assertEquals(listOf(maps, mail), viewModel.appList.value)

            viewModel.filterAppsByName("")
            runCurrent()
            assertEquals(listOf(maps, mail, camera), viewModel.appList.value)
        }
}