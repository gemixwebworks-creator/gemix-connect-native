// FILE 10B - RingtoneManager.kt
// Path: app/src/main/java/com/gemix/connect/ui/notification/RingtoneManager.kt
package com.gemix.connect.ui.notification

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object RingtoneManager {
    private var mediaPlayer: MediaPlayer? = null
    private var callerJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main)

    // JS: playGemixCallerTune() - 1800ms ku oru thadava repeat
    fun playCallerTune(ctx: Context) {
        stopAll()
        setSpeakerMode(ctx, false)
        callerJob = scope.launch {
            while (true) {
                playOnce(ctx, getCustomRingtoneUri(ctx))
                delay(1800)
            }
        }
    }

    fun stopCallerTune() {
        callerJob?.cancel(); callerJob = null
        stopPlayer()
    }

    // JS: playGemixRingtone()
    fun playRingtone(ctx: Context) {
        stopAll()
        playOnce(ctx, getCustomRingtoneUri(ctx))
    }

    // JS: gemixStopAllCallTones()
    fun stopAll() {
        callerJob?.cancel(); callerJob = null
        stopPlayer()
    }

    // JS: gemix_custom_ringtone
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

    fun clearCustomRingtone(ctx: Context) {
        ctx.getSharedPreferences("gemix_prefs", Context.MODE_PRIVATE).edit()
            .remove("gemix_custom_ringtone_uri")
            .remove("gemix_custom_ringtone_name")
            .apply()
    }

    private fun getDefaultUri(): Uri =
        android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE)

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

    // JS: gemixRouteCallAudio(useSpeaker)
    fun setSpeakerMode(ctx: Context, speakerOn: Boolean) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        am.isSpeakerphoneOn = speakerOn
    }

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
