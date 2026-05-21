package com.groupnine.safeguard.messaging

import android.Manifest
import android.R.drawable.ic_notification_overlay
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.groupnine.safeguard.MainActivity
import com.groupnine.safeguard.data.Status
import com.groupnine.safeguard.data.auth.AuthRepository
import com.groupnine.safeguard.session.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationService : FirebaseMessagingService() {
    private val authRepository = AuthRepository()

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        CoroutineScope(Dispatchers.IO).launch { authRepository.sendFcmToken(token) }
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val type = message.data["type"]
        Log.i("SafeGuard", "Received message type $type")
        if (type == "SOS") this.onSosMessage(message)
    }

    @SuppressLint("FullScreenIntentPolicy")
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun onSosMessage(message: RemoteMessage) {
        val uid = message.data["uid"] ?: return
        val name = message.data["name"] ?: return

        Session.currentUser.value?.seniors?.find { uid == it.uid }?.let {
            Session.setReport(it)
            it.status = Status.ALERT
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_to", "emergency_reporting")
            putExtra("senior_uid", uid)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            1003,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, "sos_alerts")
            .setSmallIcon(ic_notification_overlay)
            .setContentTitle("$name has fallen down!")
            .setContentText("Click to see their location.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setFullScreenIntent(pendingIntent, true)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .build()

        NotificationManagerCompat.from(this).notify(1003, notification)
    }
}