package com.gemix.connect.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class CallViewModel : ViewModel() {
    var callStatus by mutableStateOf("Idle")
        private set
    var isMuted by mutableStateOf(false)
        private set
    var isSpeakerOn by mutableStateOf(false)
        private set

    fun startSmartCall(targetName: String, isOnline: Boolean, callType: String = "audio"): String {
        return if (isOnline) {
            callStatus = "RINGING"
            "RINGING"
        } else {
            callStatus = "OFFLINE"
            "OFFLINE_PROMPT"
        }
    }

    fun toggleMute() {
        isMuted = !isMuted
    }

    fun toggleSpeaker() {
        isSpeakerOn = !isSpeakerOn
    }

    fun endCall() {
        callStatus = "Ended"
        isMuted = false
        isSpeakerOn = false
    }
}
