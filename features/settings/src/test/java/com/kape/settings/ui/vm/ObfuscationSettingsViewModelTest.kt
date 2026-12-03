package com.kape.settings.ui.vm

import com.kape.localprefs.api.ConnectionStore
import com.kape.localprefs.api.SettingsStore
import com.kape.settings.data.ObfuscationOptions
import com.kape.settings.data.OpenVpnSettings
import com.kape.settings.data.Transport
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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class ObfuscationSettingsViewModelTest {
    private val proxyEnabled = MutableStateFlow(false)
    private val openVpn = MutableStateFlow(OpenVpnSettings(transport = Transport.UDP))
    private lateinit var viewModel: ObfuscationSettingsViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        val prefs =
            mockk<SettingsStore> {
                every { isExternalProxyAppEnabled } returns proxyEnabled
                every { openVpnSettings } returns openVpn
                every { customObfuscation } returns MutableStateFlow(null)
                every { externalProxyAppPackageName } returns MutableStateFlow("")
                every { isShadowsocksObfuscationEnabled } returns MutableStateFlow(false)
                every { isAllowLocalTrafficEnabled } returns MutableStateFlow(true)
                every { selectedObfuscationOption } returns MutableStateFlow(ObfuscationOptions.PIA)
            }
        viewModel =
            ObfuscationSettingsViewModel(
                prefs = prefs,
                connectionPrefs = mockk<ConnectionStore> { every { proxyPort } returns MutableStateFlow("") },
                setTransportUseCase = mockk(),
                setAllowLocalNetwork = mockk(),
                isNumericIp = mockk(),
                router = mockk(),
                reconnectPrompt = mockk(),
            )
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a proxy app over UDP asks to switch to TCP, and stops asking once on TCP`() =
        runTest {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.showExternalProxyTcpPrompt.collect {} }
            runCurrent()
            assertFalse(viewModel.showExternalProxyTcpPrompt.value)

            proxyEnabled.value = true
            assertFalse(viewModel.showExternalProxyTcpPrompt.value)
            runCurrent()
            assertTrue(viewModel.showExternalProxyTcpPrompt.value)

            openVpn.value = OpenVpnSettings(transport = Transport.TCP)
            runCurrent()
            assertFalse(viewModel.showExternalProxyTcpPrompt.value)
        }

    @Test
    fun `ports must be numbers from 1 to 65535`() {
        assertEquals(
            listOf(true, true, false, false, false, false),
            listOf("1", "65535", "0", "65536", "", "abc").map(viewModel::isPortValid),
        )
    }
}