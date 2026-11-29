package com.gemix.connect.service

import android.app.Service
import android.content.Intent
import android.os.IBinder

class CallService : Service() {
    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val callerName = intent?.getStringExtra("callerName") ?: "VIP Contact"
        val callType = intent?.getStringExtra("callType") ?: "audio"
        FCMService.createChannel(this)
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}
