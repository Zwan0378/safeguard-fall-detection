package com.groupnine.safeguard.messaging

import android.Manifest
import android.R.drawable.ic_notification_overlay
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.groupnine.safeguard.data.Status
import com.groupnine.safeguard.data.auth.AuthRepository
import com.groupnine.safeguard.session.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.text.toDoubleOrNull

class NotificationService : FirebaseMessagingService() {
    private val authRepository = AuthRepository()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "sos_alerts",
                "sos_alerts",
                NotificationManager.IMPORTANCE_HIGH
            )

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        CoroutineScope(Dispatchers.IO).launch { authRepository.sendFcmToken(token) }
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val type = message.data["type"]
        if (type == "SOS") this.onSosMessage(message)

    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun onSosMessage(message: RemoteMessage) {
        val uid = message.data["uid"] ?: return
        val latitude = message.data["latitude"]?.toDoubleOrNull() ?: return
        val longitude = message.data["longitude"]?.toDoubleOrNull() ?: return

        val senior = Session.currentUser.value?.seniors?.find { uid == it.uid } ?: return

        senior.status = Status.ALERT

        val notification = NotificationCompat.Builder(this, "sos_alerts")
            .setContentTitle("${senior.name} has fallen down!")
            .setContentText("Click to see their location.")
            .setSmallIcon(ic_notification_overlay)
            .build()

        NotificationManagerCompat.from(this).notify(1, notification)
    }
}