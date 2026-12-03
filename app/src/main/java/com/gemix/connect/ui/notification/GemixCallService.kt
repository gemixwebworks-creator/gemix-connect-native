// FILE 10D - GemixCallService.kt
// Path: app/src/main/java/com/gemix/connect/ui/notification/GemixCallService.kt
package com.gemix.connect.ui.notification

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.gemix.connect.MainActivity

class GemixCallService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val safeIntent = intent ?: Intent()
        val callerName = safeIntent.getStringExtra("callerName") ?: "Incoming Call"
        val peerNum = safeIntent.getStringExtra("peerNum") ?: ""
        val isVideo = safeIntent.getBooleanExtra("isVideo", false)
        val label = if (isVideo) "VIP Video Call" else "VIP Voice Call"
        GemixNotificationManager.ensureChannels(this)
        val openIntent = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            putExtra("gemix_peer", peerNum)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(this, GemixChannels.SERVICE)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(callerName)
            .setContentText(label)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1001, notif, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)
        } else {
            startForeground(1001, notif)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        RingtoneManager.stopAll()
    }
}
