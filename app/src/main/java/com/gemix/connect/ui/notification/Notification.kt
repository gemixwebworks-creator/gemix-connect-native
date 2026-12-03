// ============================================================
// GEMIX CONNECT - NATIVE RESTART - FILE 10 / 11
// Path: app/src/main/java/com/gemix/connect/ui/notification/GemixNotificationManager.kt
// + app/src/main/java/com/gemix/connect/ui/notification/GemixMessagingService.kt
// + app/src/main/java/com/gemix/connect/ui/notification/GemixCallService.kt
// Source: nee anupina NEW app.js - Notification + Ringtone + Caller Tune
// ============================================================
// Ithu mattum paste pannu. File 1-9 ah thodathe.
// Adutha file: File 11 - Backup / Restore (LAST FILE)
// ============================================================
// Web JS mapping (exact):
// - window.GemixNotify.showIncomingCallNotification(callerName, callTypeLabel)
// - window.GemixNotify.cancelCallNotification()
// - window.GemixNotify.showMessageNotification(sender, preview)
// - window.playGemixRingtone() / gemixStopAllCallTones()
// - window.playGemixCallerTune() / stopGemixCallerTune() - synth [523.25, 783.99, 1046.5, 1567.98] every 1800ms
// - window.playGemixSynthTone(kind): notification [880,1320], caller [523.25,783.99,1046.5,1567.98], ringtone [659.25,987.77,1318.51,1975.53]
// - gemix_custom_ringtone / gemix_custom_ringtone_name in localStorage
// - GemixAudio.startCallAudio() / setSpeaker(speakerOn) / stop
// - gemixRouteCallAudio(false) default speaker OFF
// - Native: FCM data message -> Foreground Service -> Full-screen incoming call
// ============================================================
package com.gemix.connect.ui.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.gemix.connect.MainActivity
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ============================================================
// CHANNELS - Android 8+ ku must
// ============================================================
object GemixChannels {
    const val CALL = "gemix_call_channel"
    const val MESSAGE = "gemix_message_channel"
    const val SERVICE = "gemix_foreground_service"
    const val MISC = "gemix_misc_channel"
}

// ============================================================
// FILE 10A - GemixNotificationManager
// Path: ui/notification/GemixNotificationManager.kt
// JS: GemixNotify.showIncomingCallNotification / cancelCallNotification
// ============================================================
object GemixNotificationManager {

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // Call channel - HIGH, bypass DND laam, full-screen intent ku
        nm.createNotificationChannel(NotificationChannel(GemixChannels.CALL, "Gemix Calls", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Incoming VIP Voice / Video Calls"
            setSound(null, null) // Sound ah RingtoneManager la kaiyaaluvom - Web la synth tone maari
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
        // Accept / Decline - MainActivity la handle pannu (File 9 CallViewModel)
        val acceptIntent = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("gemix_call_action", "accept"); putExtra("gemix_peer", peerNum)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val declineIntent = PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("gemix_call_action", "decline"); putExtra("gemix_peer", peerNum)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        var notif = NotificationCompat.Builder(ctx, GemixChannels.CALL)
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

// ============================================================
// FILE 10B - RingtoneManager (Caller Tune + Ringtone + Synth)
// Path: ui/notification/GemixRingtoneManager.kt
// JS: playGemixSynthTone(kind) - ToneGenerator ku close native version
// ============================================================
object GemixRingtoneManager {
    private var mediaPlayer: MediaPlayer? = null
    private var callerJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main)

    // JS notes: caller [523.25, 783.99, 1046.5, 1567.98], ringtone [659.25, 987.77, 1318.51, 1975.53], notification [880, 1320]
    // Native la synth oscillator illa - athaan system ringtone / custom file ah use pannuvom
    // Custom ringtone iruntha athu, illana default Gemix ringtone (system)

    // JS: playGemixCallerTune() - caller ku kekura tune, 1800ms ku oru thadava repeat
    fun playCallerTune(ctx: Context) {
        stopAll()
        // JS: gemixRouteCallAudio(false) - speaker OFF default
        setSpeakerMode(ctx, false)
        callerJob = scope.launch {
            while (true) {
                playOnce(ctx, getCustomRingtoneUri(ctx))
                delay(1800) // JS interval 1800ms
            }
        }
    }

    // JS: stopGemixCallerTune()
    fun stopCallerTune() {
        callerJob?.cancel(); callerJob = null
        stopPlayer()
    }

    // JS: playGemixRingtone() - incoming call ku
    fun playRingtone(ctx: Context) {
        stopAll()
        playOnce(ctx, getCustomRingtoneUri(ctx))
    }

    // JS: gemixStopAllCallTones()
    fun stopAll() {
        callerJob?.cancel(); callerJob = null
        stopPlayer()
    }

    // JS: setGemixCustomRingtoneFromFile - localStorage gemix_custom_ringtone (dataUrl)
    // Native: SessionManager la customRingtoneUri nu save pannu, inga read pannu
    fun getCustomRingtoneUri(ctx: Context): Uri {
        val prefs = ctx.getSharedPreferences("gemix_prefs", Context.MODE_PRIVATE)
        val saved = prefs.getString("gemix_custom_ringtone_uri", null)
        if (!saved.isNullOrEmpty()) {
            try { return Uri.parse(saved) } catch (_: Exception) {}
        }
        return getDefaultUri()
    }

    fun setCustomRingtoneUri(ctx: Context, uri: Uri) {
        ctx.getSharedPreferences("gemix_prefs", Context.MODE_PRIVATE).edit()
            .putString("gemix_custom_ringtone_uri", uri.toString())
            .putString("gemix_custom_ringtone_name", uri.lastPathSegment ?: "Custom Ringtone")
            .apply()
    }

    // JS: clearGemixCustomRingtone() - "Back to Gemix Ringtone"
    fun clearCustomRingtone(ctx: Context) {
        ctx.getSharedPreferences("gemix_prefs", Context.MODE_PRIVATE).edit()
            .remove("gemix_custom_ringtone_uri")
            .remove("gemix_custom_ringtone_name")
            .apply()
    }

    private fun getDefaultUri(): Uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)

    private fun playOnce(ctx: Context, uri: Uri) {
        try {
            stopPlayer()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .build())
                setDataSource(ctx, uri)
                isLooping = false
                prepare()
                start()
            }
        } catch (_: Exception) {}
    }

    private fun stopPlayer() {
        try { mediaPlayer?.stop() } catch (_: Exception) {}
        try { mediaPlayer?.release() } catch (_: Exception) {}
        mediaPlayer = null
    }

    // JS: gemixRouteCallAudio(useSpeaker) + GemixAudio.setSpeaker()
    fun setSpeakerMode(ctx: Context, speakerOn: Boolean) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        am.isSpeakerphoneOn = speakerOn
    }

    // JS: GemixAudio.startCallAudio() - call la audio route
    fun startCallAudio(ctx: Context) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        am.isMicrophoneMute = false
    }

    fun stopCallAudio(ctx: Context) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        try { am.mode = AudioManager.MODE_NORMAL } catch (_: Exception) {}
    }
}

// Default ringtone URI helper

// ============================================================
// FILE 10C - GemixMessagingService (FCM)
// Path: ui/notification/GemixMessagingService.kt
// JS: Web la onSnapshot listener thaan - Native la FCM data message
// AndroidManifest la <service android:name=".ui.notification.GemixMessagingService">
//   <intent-filter><action android:name="com.google.firebase.MESSAGING_EVENT"/></intent-filter>
// ============================================================
class GemixMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Firestore users/{myGemixNum} la fcmToken nu save pannu - MainActivity la pannu
        getSharedPreferences("gemix_prefs", MODE_PRIVATE).edit().putString("gemix_fcm_token", token).apply()
    }

    override fun onMessageReceived(msg: RemoteMessage) {
        super.onMessageReceived(msg)
        val data = msg.data
        val type = data["type"] ?: "message"
        var callerName = data["callerName"] ?: data["senderName"] ?: "Gemix"
        var peerNum = data["peerGemixNum"] ?: data["callerGemixNum"] ?: ""
        when (type) {
            "call", "incoming_call" -> {
                var isVideo = data["isVideo"] == "true"
                var label = if (isVideo) "VIP Video Call" else "VIP Voice Call"
                // Foreground service start pannu - Call screen kaatu
                val svc = Intent(this, GemixCallService::class.java).apply {
                    putExtra("callerName", callerName); putExtra("peerNum", peerNum); putExtra("isVideo", isVideo)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc) else startService(svc)
                GemixNotificationManager.showIncomingCall(this, callerName, label, peerNum)
                GemixRingtoneManager.playRingtone(this)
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

// ============================================================
// FILE 10D - GemixCallService (Foreground Service)
// Path: ui/notification/GemixCallService.kt
// JS: Web la app open iruntha mattum ringtone - Native la background layum ring aaganum na
// ithu must. Android 14+ la FOREGROUND_SERVICE_PHONE_CALL permission venum.
// ============================================================
class GemixCallService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val callerName = intent?.getStringExtra("callerName") ?: "Incoming Call"
        val peerNum = intent?.getStringExtra("peerNum") ?: ""
        val isVideo = intent?.getBooleanExtra("isVideo", false) ?: false
        val label = if (isVideo) "VIP Video Call" else "VIP Voice Call"
        GemixNotificationManager.ensureChannels(this)
        val callIntent = Intent(this, MainActivity::class.java)
        callIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        callIntent.putExtra("gemix_peer", peerNum)
        val openIntent = PendingIntent.getActivity(this, 0, callIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(this, GemixChannels.SERVICE)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(callerName)
            .setContentText(label)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
        // Android 14+ la type: dataSync / phoneCall - Manifest la declare pannu
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1001, notif, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)
        } else {
            startForeground(1001, notif)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        GemixRingtoneManager.stopAll()
    }
}
