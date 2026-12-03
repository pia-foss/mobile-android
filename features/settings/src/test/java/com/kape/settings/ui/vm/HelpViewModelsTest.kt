package com.kape.settings.ui.vm

import com.kape.contracts.AppInfo
import com.kape.contracts.AppUpdateStatus
import com.kape.contracts.DebugLogCleaner
import com.kape.localprefs.api.ConsentStore
import com.kape.localprefs.api.SettingsStore
import com.kape.settings.domain.usecase.SendDebugReportUseCase
import com.kape.vpnconnect.domain.GetLogsUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class HelpViewModelsTest {
    private val sendDebugReport = mockk<SendDebugReportUseCase>()

    private val helpViewModel by lazy {
        HelpViewModel(
            router = mockk(),
            consentPrefs = mockk<ConsentStore> { every { allowSharing } returns MutableStateFlow(false) },
            setDebugLogging = mockk(),
            sendDebugReport = sendDebugReport,
            appUpdateStatus = mockk<AppUpdateStatus> { every { hasUpdateAvailable } returns MutableStateFlow(false) },
            appInfo =
                mockk<AppInfo> {
                    every { versionName } returns "4.1.6"
                    every { versionCode } returns 912
                },
            prefs = mockk<SettingsStore> { every { isDebugLoggingEnabled } returns MutableStateFlow(false) },
        )
    }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `sending logs exposes the report id until it is reset`() =
        runTest {
            coEvery { sendDebugReport() } returns "ABC123"

            helpViewModel.sendLogs()
            assertNull(helpViewModel.requestId.value)
            runCurrent()
            assertEquals("ABC123", helpViewModel.requestId.value)

            helpViewModel.resetRequestId()
            assertNull(helpViewModel.requestId.value)
        }

    @Test
    fun `a failed report still finishes, with an empty id`() =
        runTest {
            coEvery { sendDebugReport() } returns null

            helpViewModel.sendLogs()
            runCurrent()

            assertEquals("", helpViewModel.requestId.value)
        }

    @Test
    fun `app version shows the name and the code`() {
        assertEquals("4.1.6 (912)", helpViewModel.getAppVersion())
    }

    @Test
    fun `debug logs are loaded, and clearing them deletes the stored logs and empties the list`() =
        runTest {
            val cleaner = mockk<DebugLogCleaner> { coEvery { clearDebugLogs() } returns Unit }
            val viewModel = DebugLogsViewModel(mockk<GetLogsUseCase> { coEvery { getDebugLogs() } returns listOf("a", "b") }, cleaner)
            assertEquals(emptyList<String>(), viewModel.debugLogs.value)
            runCurrent()
            assertEquals(listOf("a", "b"), viewModel.debugLogs.value)

            viewModel.clearDebugLogs()
            coVerify(exactly = 0) { cleaner.clearDebugLogs() }
            runCurrent()

            coVerify(exactly = 1) { cleaner.clearDebugLogs() }
            assertEquals(emptyList<String>(), viewModel.debugLogs.value)
        }
}