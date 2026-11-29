package com.gemix.connect.webrtc

object WebRTCManager {
    const val VIDEO_WIDTH = 640
    const val VIDEO_HEIGHT = 480
    const val MAX_FRAME_RATE = 24
    const val MAX_BITRATE = 550000

    val stunServers = listOf(
        "stun:stun1.l.google.com:19302",
        "stun:stun2.l.google.com:19302"
    )

    var useFrontCamera = true

    fun switchCamera() {
        useFrontCamera = !useFrontCamera
    }

    fun getVideoConstraints(isFront: Boolean): String {
        return "facingMode=${if (isFront) "user" else "environment"}, ${VIDEO_WIDTH}x${VIDEO_HEIGHT}, ${MAX_FRAME_RATE}fps"
    }
}
