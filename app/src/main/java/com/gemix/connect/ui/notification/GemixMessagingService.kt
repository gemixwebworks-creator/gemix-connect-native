// FILE 10C - GemixMessagingService.kt
// Path: app/src/main/java/com/gemix/connect/ui/notification/GemixMessagingService.kt
package com.gemix.connect.ui.notification

import android.content.Intent
import android.os.Build
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class GemixMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        getSharedPreferences("gemix_prefs", MODE_PRIVATE).edit().putString("gemix_fcm_token", token).apply()
    }

    override fun onMessageReceived(msg: RemoteMessage) {
        super.onMessageReceived(msg)
        val data = msg.data
        val type = data["type"] ?: "message"
        val callerName = data["callerName"] ?: data["senderName"] ?: "Gemix"
        val peerNum = data["peerGemixNum"] ?: data["callerGemixNum"] ?: ""
        when (type) {
            "call", "incoming_call" -> {
                val isVideo = data["isVideo"] == "true"
                val label = if (isVideo) "VIP Video Call" else "VIP Voice Call"
                val svc = Intent(this, GemixCallService::class.java).apply {
                    putExtra("callerName", callerName); putExtra("peerNum", peerNum); putExtra("isVideo", isVideo)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc) else startService(svc)
                GemixNotificationManager.showIncomingCall(this, callerName, label, peerNum)
                RingtoneManager.playRingtone(this)
            }
            "message" -> {
                val preview = data["preview"] ?: data["body"] ?: "New message"
                GemixNotificationManager.showMessage(this, callerName, preview, peerNum)
            }
            "missed_call" -> {
                GemixNotificationManager.showMessage(this, callerName, "Missed VIP Call", peerNum)
            }
        }
    }
}
