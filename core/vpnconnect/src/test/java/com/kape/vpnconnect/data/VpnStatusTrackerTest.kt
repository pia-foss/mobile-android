package com.kape.vpnconnect.data

import android.content.Context
import com.kape.data.ConnectionStatus
import com.kape.platformsdk.vpn.service.models.KapeVPNConnectionStatus
import com.kape.platformsdk.vpn.service.models.KapeVpnTunnelError
import com.kape.ui.R
import com.kape.vpnconnect.utils.NotificationHandler
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VpnStatusTrackerTest {
    private val context: Context = mockk { every { getString(any()) } answers { template(firstArg()) } }
    private val notificationHandler: NotificationHandler =
        mockk {
            justRun { update(any()) }
            justRun { cancel() }
        }
    private val tracker = VpnStatusTracker(context, notificationHandler, TestScope())

    @Test
    fun `starts disconnected`() {
        assertEquals(ConnectionStatus.DISCONNECTED, tracker.status.value)
        assertEquals(title(R.string.vpn_not_protected), tracker.title.value)
    }

    @Test
    fun `maps every sdk status to a status and its title`() {
        val expected =
            mapOf(
                KapeVPNConnectionStatus.Connecting to (ConnectionStatus.CONNECTING to title(R.string.connecting)),
                KapeVPNConnectionStatus.Connected to (ConnectionStatus.CONNECTED to title(R.string.vpn_protected_to_format, "00:00:00")),
                KapeVPNConnectionStatus.Reconnecting to (ConnectionStatus.RECONNECTING to title(R.string.reconnecting)),
                KapeVPNConnectionStatus.Paused to (ConnectionStatus.PAUSED to title(R.string.not_connected)),
                KapeVPNConnectionStatus.Disconnecting to (ConnectionStatus.DISCONNECTING to title(R.string.vpn_not_protected)),
                KapeVPNConnectionStatus.Disconnected to (ConnectionStatus.DISCONNECTED to title(R.string.vpn_not_protected)),
            )

        expected.forEach { (sdkStatus, statusAndTitle) ->
            tracker.onSdkStatusChanged(sdkStatus)

            assertEquals(statusAndTitle.first, tracker.status.value, "status for $sdkStatus")
            assertEquals(statusAndTitle.second, tracker.title.value, "title for $sdkStatus")
        }
    }

    @Test
    fun `same status twice updates the notification once`() {
        tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Connecting)
        tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Connecting)

        verify(exactly = 1) { notificationHandler.update(ConnectionStatus.CONNECTING.toString()) }
    }

    @Test
    fun `connected timer - runs while connected, once, and stops on disconnect`() =
        runTest {
            val tracker = VpnStatusTracker(context, notificationHandler, backgroundScope)
            val timers = backgroundScope.coroutineContext.job.children

            tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Connected)
            tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Reconnecting)
            tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Connected)
            advanceTimeBy(1_500)

            assertEquals(1, timers.count { it.isActive })
            assertEquals(title(R.string.vpn_protected_to_format, "00:00:00"), tracker.title.value)

            tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Disconnected)
            runCurrent()

            assertEquals(0, timers.count { it.isActive })

            tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Connected)

            assertEquals(1, timers.count { it.isActive })
        }

    @Test
    fun `onTunnelError - keeps the last error`() {
        val error: KapeVpnTunnelError = mockk()

        tracker.onTunnelError(error)
        assertSame(error, tracker.lastTunnelError.value)

        tracker.onTunnelError(null)
        assertNull(tracker.lastTunnelError.value)
    }

    @Test
    fun `formatElapsed - hours, minutes and seconds`() {
        assertEquals("00:00:00", formatElapsed(999))
        assertEquals("00:00:59", formatElapsed(59_999))
        assertEquals("01:02:03", formatElapsed(3_723_000))
        assertEquals("100:00:00", formatElapsed(360_000_000))
    }

    @Test
    fun `disconnecting after a connection cancels the notification instead of updating it`() {
        tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Connecting)
        tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Disconnected)

        verify(exactly = 1) { notificationHandler.cancel() }
        verify(exactly = 0) { notificationHandler.update(ConnectionStatus.DISCONNECTED.toString()) }
    }

    @Test
    fun `non-disconnected status changes update the notification`() {
        tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Connecting)
        tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Reconnecting)

        verify { notificationHandler.update(ConnectionStatus.CONNECTING.toString()) }
        verify { notificationHandler.update(ConnectionStatus.RECONNECTING.toString()) }
        verify(exactly = 0) { notificationHandler.cancel() }
    }

    @Test
    fun `repeated disconnected status does not touch the notification`() {
        tracker.onSdkStatusChanged(KapeVPNConnectionStatus.Disconnected)

        verify(exactly = 0) { notificationHandler.cancel() }
        verify(exactly = 0) { notificationHandler.update(any()) }
    }

    // Like the real strings, only the connected title has a placeholder.
    private fun template(resId: Int) = if (resId == R.string.vpn_protected_to_format) "title $resId %s" else "title $resId"

    private fun title(
        resId: Int,
        elapsed: String = "",
    ) = template(resId).format(elapsed)
}