package com.kape.vpnconnect.utils

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import com.kape.data.NOTIFICATION_ID
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test

class NotificationHandlerTest {
    private val notificationManager: NotificationManager =
        mockk {
            justRun { notify(any(), any()) }
            justRun { cancel(any()) }
        }
    private val context: Context = mockk { every { getSystemService(NotificationManager::class.java) } returns notificationManager }
    private val notification: Notification = mockk()
    private val vpnNotificationManager: VpnNotificationManager = mockk()
    private val handler = NotificationHandler(context, vpnNotificationManager)

    @Test
    fun `update - shows the notification with the new status`() {
        every { vpnNotificationManager.updateStatusText("Connected") } returns notification

        handler.update("Connected")

        verify { notificationManager.notify(NOTIFICATION_ID, notification) }
    }

    @Test
    fun `updateConnectionInfo - shows the notification with the new title and intent`() {
        val intent: PendingIntent = mockk()
        every { vpnNotificationManager.updateConnectionInfo("Germany", intent) } returns notification

        handler.updateConnectionInfo("Germany", intent)

        verify { notificationManager.notify(NOTIFICATION_ID, notification) }
    }

    @Test
    fun `cancel - removes the notification`() {
        handler.cancel()

        verify { notificationManager.cancel(NOTIFICATION_ID) }
    }
}