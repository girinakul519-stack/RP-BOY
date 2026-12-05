package com.example.notifications

import android.util.Log
import com.example.util.AlarmAndNotificationHelper
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class RpBoyMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("RpBoyFCM", "FCM registration token refreshed")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title ?: message.data["title"] ?: "RP BOY ADMIN"
        val body = message.notification?.body ?: message.data["body"] ?: "New distributor office alert"
        AlarmAndNotificationHelper.showSystemNotification(
            context = applicationContext,
            notificationId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
            title = title,
            body = body
        )
    }
}
