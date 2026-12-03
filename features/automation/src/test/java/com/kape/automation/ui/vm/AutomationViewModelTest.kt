package com.kape.automation.ui.vm

import com.kape.automation.domain.AutomationServiceControl
import com.kape.automation.domain.EditNetworkRulesUseCase
import com.kape.automation.domain.EnableAutomationUseCase
import com.kape.automation.domain.NetworkObserver
import com.kape.automation.domain.NetworkRulesRepository
import com.kape.automation.domain.ObserveAutomationEnabledUseCase
import com.kape.automation.domain.ObserveNetworkRulesUseCase
import com.kape.automation.domain.ToggleAutomationUseCase
import com.kape.contracts.LocationPermissionStatus
import com.kape.contracts.Router
import com.kape.data.AutomationBackgroundLocation
import com.kape.data.AutomationLocation
import com.kape.localprefs.api.SettingsStore
import com.kape.networkmanagement.data.NetworkBehavior
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class AutomationViewModelTest {
    private var enabled = false
    private var fineLocation = true
    private var backgroundLocation = true
    private val router = mockk<Router> { justRun { updateDestination(any()) } }
    private val settingsPrefs =
        mockk<SettingsStore> {
            every { isAutomationEnabled } returns MutableStateFlow(false)
            coEvery { isAutomationEnabledNow() } answers { enabled }
            coJustRun { setAutomationEnabled(any()) }
        }
    private val monitor =
        mockk<NetworkObserver> {
            every { ssid } returns MutableStateFlow(null)
            coJustRun { reapplyRules() }
        }
    private val service =
        mockk<AutomationServiceControl> {
            justRun { start() }
            justRun { stop() }
        }
    private val rules =
        mockk<NetworkRulesRepository> {
            every { getRules() } returns emptyFlow()
            coJustRun { addRule(any(), any()) }
        }
    private val permissions =
        mockk<LocationPermissionStatus> {
            every { isFineLocationPermissionGranted() } answers { fineLocation }
            every { isBackgroundLocationPermissionGranted() } answers { backgroundLocation }
        }
    private lateinit var viewModel: AutomationViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        val enable = EnableAutomationUseCase(settingsPrefs, service, monitor)
        viewModel =
            AutomationViewModel(
                router = router,
                locationPermissions = permissions,
                networkObserver = monitor,
                enableAutomation = enable,
                toggleAutomation = ToggleAutomationUseCase(settingsPrefs, service, permissions, enable),
                editRules = EditNetworkRulesUseCase(rules, monitor),
                observeAutomationEnabled = ObserveAutomationEnabledUseCase(settingsPrefs),
                observeRules = ObserveNetworkRulesUseCase(rules),
            )
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `turning automation on starts the service and applies the rules`() =
        runTest {
            viewModel.onAutomationToggled()
            runCurrent()

            coVerifyOrder {
                settingsPrefs.setAutomationEnabled(true)
                service.start()
                monitor.reapplyRules()
            }
        }

    @Test
    fun `turning automation off stops the service`() =
        runTest {
            enabled = true

            viewModel.onAutomationToggled()
            runCurrent()

            coVerify { settingsPrefs.setAutomationEnabled(false) }
            verify { service.stop() }
        }

    @Test
    fun `without location access, turning it on asks for the missing permission`() =
        runTest {
            fineLocation = false
            viewModel.onAutomationToggled()
            runCurrent()
            verify { router.updateDestination(AutomationLocation) }

            fineLocation = true
            backgroundLocation = false
            viewModel.onAutomationToggled()
            runCurrent()
            verify { router.updateDestination(AutomationBackgroundLocation) }

            verify(exactly = 0) { service.start() }
        }

    @Test
    fun `changing a rule applies it to the current network once saved`() =
        runTest {
            viewModel.addRule("\"Cafe\"", NetworkBehavior.AlwaysConnect)
            runCurrent()

            coVerifyOrder {
                rules.addRule("\"Cafe\"", NetworkBehavior.AlwaysConnect)
                monitor.reapplyRules()
            }
        }
}