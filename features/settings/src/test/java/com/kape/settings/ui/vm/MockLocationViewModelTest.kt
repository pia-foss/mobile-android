package com.kape.settings.ui.vm

import com.kape.contracts.Router
import com.kape.localprefs.api.SettingsStore
import com.kape.location.mocklocation.MockLocationManager
import io.mockk.coEvery
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.justRun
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
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class MockLocationViewModelTest {
    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `picking PIA as the mock location app turns mock location on, then goes back`() =
        runTest {
            val prefs =
                mockk<SettingsStore> {
                    every { isMockLocationEnabled } returns MutableStateFlow(false)
                    coEvery { setMockLocationEnabled(any()) } returns Unit
                }
            val router = mockk<Router> { justRun { navigateBack() } }
            val viewModel =
                MockLocationViewModel(
                    prefs = prefs,
                    mockLocationManager = mockk<MockLocationManager> { every { mockLocationAppSelected } returns MutableStateFlow(false) },
                    router = router,
                )

            viewModel.onMockLocationAppSelected()
            runCurrent()

            coVerifyOrder {
                prefs.setMockLocationEnabled(true)
                router.navigateBack()
            }
        }
}