package com.kape.router

import com.kape.data.Connection
import com.kape.data.Settings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

internal class RouterImplTest {
    private val router = RouterImpl()

    @Test
    fun `starts with no destination and no back request`() {
        assertNull(router.getNavigationState().value)
        assertFalse(router.getBackState().value)
    }

    @Test
    fun `updateDestination publishes the latest destination`() {
        router.updateDestination(Settings)
        assertEquals(Settings, router.getNavigationState().value)

        router.updateDestination(Connection)
        assertEquals(Connection, router.getNavigationState().value)
    }

    @Test
    fun `resetNavigation clears the destination`() {
        router.updateDestination(Settings)

        router.resetNavigation()

        assertNull(router.getNavigationState().value)
    }

    @Test
    fun `navigateBack requests back until reset`() {
        router.navigateBack()
        assertTrue(router.getBackState().value)

        router.resetBack()
        assertFalse(router.getBackState().value)
    }

    @Test
    fun `navigation and back state are independent`() {
        router.updateDestination(Settings)
        router.navigateBack()

        router.resetBack()
        assertEquals(Settings, router.getNavigationState().value)

        router.navigateBack()
        router.resetNavigation()
        assertTrue(router.getBackState().value)
    }
}