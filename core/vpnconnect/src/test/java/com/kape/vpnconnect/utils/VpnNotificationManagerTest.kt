package com.kape.vpnconnect.utils

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import com.kape.vpnconnect.R
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.unmockkConstructor
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class VpnNotificationManagerTest {
    private val context: Context = mockk()
    private val notification: Notification = mockk()
    private val intent: PendingIntent = mockk()
    private val manager = VpnNotificationManager(context)

    @BeforeEach
    fun setUp() {
        mockkConstructor(Notification.Builder::class)
        every { anyConstructed<Notification.Builder>().build() } returns notification
    }

    @AfterEach
    fun tearDown() {
        unmockkConstructor(Notification.Builder::class)
    }

    @Test
    fun `builds an ongoing service notification`() {
        assertSame(notification, manager.updateStatusText("Connecting"))

        verify {
            anyConstructed<Notification.Builder>().setSmallIcon(R.drawable.ic_stat_pia_robot_white)
            anyConstructed<Notification.Builder>().setCategory(Notification.CATEGORY_SERVICE)
            anyConstructed<Notification.Builder>().setOngoing(true)
        }
    }

    @Test
    fun `updateConnectionInfo - sets the title and intent without any status yet`() {
        assertSame(notification, manager.updateConnectionInfo("Germany", intent))

        verify {
            anyConstructed<Notification.Builder>().setContentTitle("Germany")
            anyConstructed<Notification.Builder>().setContentIntent(intent)
        }
        verify(exactly = 0) { anyConstructed<Notification.Builder>().setContentText(any()) }
    }

    @Test
    fun `updateStatusText - keeps the title and intent set before`() {
        manager.updateConnectionInfo("Germany", intent)

        manager.updateStatusText("Connected")

        verify(exactly = 2) { anyConstructed<Notification.Builder>().setContentTitle("Germany") }
        verify(exactly = 2) { anyConstructed<Notification.Builder>().setContentIntent(intent) }
        verify(exactly = 1) { anyConstructed<Notification.Builder>().setContentText("Connected") }
    }

    @Test
    fun `updateContentIntent - keeps the status set before`() {
        manager.updateStatusText("Connected")

        assertSame(notification, manager.updateContentIntent(intent))

        verify(exactly = 2) { anyConstructed<Notification.Builder>().setContentText("Connected") }
        verify(exactly = 1) { anyConstructed<Notification.Builder>().setContentIntent(intent) }
        verify(exactly = 2) { anyConstructed<Notification.Builder>().setContentTitle("") }
    }
}