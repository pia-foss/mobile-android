package com.kape.router

import com.kape.contracts.Router
import com.kape.data.Settings
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test

internal class NavigatorTest {
    private val router = mockk<Router>(relaxUnitFun = true)
    private val navigator = Navigator(router)

    @Test
    fun `navigateTo updates the router destination`() {
        navigator.navigateTo(Settings)

        verify(exactly = 1) { router.updateDestination(Settings) }
    }

    @Test
    fun `navigateBack navigates the router back`() {
        navigator.navigateBack()

        verify(exactly = 1) { router.navigateBack() }
    }
}