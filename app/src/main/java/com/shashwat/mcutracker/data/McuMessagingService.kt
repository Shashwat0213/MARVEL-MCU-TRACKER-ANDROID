package com.shashwat.mcutracker.data

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Handles background/closed-app push notifications sent via Firebase Cloud Messaging
 * (topic: "mcu-updates").
 */
class McuMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "⚡ MCU Tracker Update"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: "New movies or updates are available in MCU Tracker!"
        NotificationHelper.showUpdateNotification(
            context = this,
            title = title,
            message = body,
            id = (System.currentTimeMillis() and 0xFFFF).toInt()
        )
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Token refresh handled automatically for topic "mcu-updates"
    }
}
