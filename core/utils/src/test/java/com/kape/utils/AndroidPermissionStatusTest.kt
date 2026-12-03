package com.kape.utils

import android.content.Context
import android.content.Intent
import android.net.VpnService
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

// Build.VERSION.SDK_INT is 0 in unit tests, so only the pre-Tiramisu notification branch is reachable.
internal class AndroidPermissionStatusTest {
    private val context = mockk<Context>()
    private val status = AndroidPermissionStatus(context)

    @BeforeEach
    fun setUp() {
        mockkStatic(VpnService::class)
    }

    @AfterEach
    fun tearDown() {
        unmockkStatic(VpnService::class)
    }

    @Test
    fun `vpn profile is installed when no consent intent is needed`() {
        every { VpnService.prepare(context) } returns null

        assertTrue(status.isVpnProfileInstalled())
    }

    @Test
    fun `vpn profile is not installed when a consent intent is needed`() {
        every { VpnService.prepare(context) } returns mockk<Intent>()

        assertFalse(status.isVpnProfileInstalled())
    }

    @Test
    fun `vpn profile is not installed when the vpn framework is unavailable`() {
        every { VpnService.prepare(context) } throws IllegalStateException()

        assertFalse(status.isVpnProfileInstalled())
    }

    @Test
    fun `notifications are allowed before Android 13`() {
        assertTrue(status.areNotificationsAllowed())
    }
}