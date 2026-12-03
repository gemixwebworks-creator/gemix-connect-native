// FILE 10A - GemixNotificationManager.kt
// Path: app/src/main/java/com/gemix/connect/ui/notification/GemixNotificationManager.kt
package com.gemix.connect.ui.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.gemix.connect.MainActivity

object GemixChannels {
    const val CALL = "gemix_call_channel"
    const val MESSAGE = "gemix_message_channel"
    const val SERVICE = "gemix_foreground_service"
    const val MISC = "gemix_misc_channel"
}

object GemixNotificationManager {

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(GemixChannels.CALL, "Gemix Calls", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Incoming VIP Voice / Video Calls"
            setSound(null, null)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        })
        nm.createNotificationChannel(NotificationChannel(GemixChannels.MESSAGE, "Gemix Messages", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "New Gemix messages"
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        })
        nm.createNotificationChannel(NotificationChannel(GemixChannels.SERVICE, "Gemix Service", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Gemix is running in background"
            setSound(null, null)
        })
        nm.createNotificationChannel(NotificationChannel(GemixChannels.MISC, "Gemix Updates", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun openAppIntent(ctx: Context, peerNum: String = ""): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            if (peerNum.isNotEmpty()) putExtra("gemix_peer", peerNum)
        }
        return PendingIntent.getActivity(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    // JS: showIncomingCallNotification(callerName, "VIP Voice Call" / "VIP Video Call")
    fun showIncomingCall(ctx: Context, callerName: String, callTypeLabel: String, peerNum: String) {
        ensureChannels(ctx)
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val acceptIntent = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("gemix_call_action", "accept"); putExtra("gemix_peer", peerNum)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val declineIntent = PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("gemix_call_action", "decline"); putExtra("gemix_peer", peerNum)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(ctx, GemixChannels.CALL)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(callerName)
            .setContentText(callTypeLabel)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(openAppIntent(ctx, peerNum), true)
            .setAutoCancel(false)
            .setOngoing(true)
            .addAction(android.R.drawable.sym_call_incoming, "Accept", acceptIntent)
            .addAction(android.R.drawable.sym_call_missed, "Decline", declineIntent)
            .build()
        nm.notify(1001, notif)
    }

    // JS: cancelCallNotification()
    fun cancelCallNotification(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(1001)
    }

    // JS: showMessageNotification(sender, preview)
    fun showMessage(ctx: Context, senderName: String, preview: String, peerNum: String) {
        ensureChannels(ctx)
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(ctx, GemixChannels.MESSAGE)
            .setSmallIcon(android.R.drawable.sym_action_chat)
            .setContentTitle(senderName)
            .setContentText(preview)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(ctx, peerNum))
            .build()
        nm.notify(2001 + peerNum.hashCode() % 1000, notif)
    }
}
