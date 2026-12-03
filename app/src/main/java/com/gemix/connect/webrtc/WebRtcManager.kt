package com.gemix.connect.webrtc

import android.content.Context
import com.gemix.connect.ui.call.CallViewModel
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

class WebRtcManager(
    private val context: Context,
    private val onIceCandidate: (IceCandidate) -> Unit,
    private val onRemoteVideoTrack: (VideoTrack?) -> Unit,
    private val onConnectionConnected: () -> Unit,
    private val onConnectionClosed: () -> Unit
) {
    private val eglBase: EglBase = EglBase.create()
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var audioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var videoTrack: VideoTrack? = null
    private var videoCapturer: VideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var useFrontCamera: Boolean = true
    private var isVideoEnabled: Boolean = false
    private val pendingIceCandidates = mutableListOf<IceCandidate>()
    private var hasRemoteDescription = false

    fun eglContext(): EglBase.Context = eglBase.eglBaseContext

    fun initRenderer(renderer: SurfaceViewRenderer, isLocal: Boolean) {
        try {
            renderer.init(eglBase.eglBaseContext, null)
            renderer.setMirror(isLocal && useFrontCamera)
            renderer.setEnableHardwareScaler(true)
        } catch (_: Exception) {
        }
    }

    fun releaseRenderer(renderer: SurfaceViewRenderer?) {
        try {
            renderer?.release()
        } catch (_: Exception) {
        }
    }

    fun startCallSession(isVideo: Boolean, frontCamera: Boolean) {
        this.isVideoEnabled = isVideo
        this.useFrontCamera = frontCamera
        ensureFactory()
        createPeerConnection()
        setupLocalMedia(isVideo, frontCamera)
    }

    private fun ensureFactory() {
        if (factory != null) return
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                .createInitializationOptions()
        )
        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
    }

    private fun createPeerConnection() {
        val iceServers = buildList {
            CallViewModel.STUN_URLS.forEach { url ->
                add(PeerConnection.IceServer.builder(url).createIceServer())
            }
            add(
                PeerConnection.IceServer.builder(CallViewModel.TURN_URL)
                    .setUsername("openrelayproject")
                    .setPassword("openrelayproject")
                    .createIceServer()
            )
        }
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        peerConnection = factory?.createPeerConnection(
            rtcConfig,
            object : PeerConnection.Observer {
                override fun onIceCandidate(candidate: IceCandidate?) {
                    candidate?.let { onIceCandidate(it) }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                    when (newState) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> onConnectionConnected()
                        PeerConnection.IceConnectionState.FAILED,
                        PeerConnection.IceConnectionState.DISCONNECTED,
                        PeerConnection.IceConnectionState.CLOSED -> onConnectionClosed()
                        else -> Unit
                    }
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) {}
                override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}
                override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}
                override fun onAddStream(stream: MediaStream?) {
                    val remoteVideo = stream?.videoTracks?.firstOrNull()
                    if (remoteVideo != null) {
                        onRemoteVideoTrack(remoteVideo)
                    }
                }

                override fun onRemoveStream(stream: MediaStream?) {
                    onRemoteVideoTrack(null)
                }

                override fun onDataChannel(channel: DataChannel?) {}
                override fun onRenegotiationNeeded() {}
                override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                    val track = receiver?.track() as? VideoTrack
                    if (track != null) {
                        onRemoteVideoTrack(track)
                    }
                }
            }
        )
    }

    private fun setupLocalMedia(isVideo: Boolean, frontCamera: Boolean) {
        val pcFactory = factory ?: return
        val pc = peerConnection ?: return

        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
        }
        audioSource = pcFactory.createAudioSource(audioConstraints)
        audioTrack = pcFactory.createAudioTrack("gemix_audio_track", audioSource).apply {
            setEnabled(true)
        }
        audioTrack?.let { pc.addTrack(it, listOf("gemix_stream")) }

        if (isVideo) {
            val enumerator: CameraEnumerator = if (Camera2Enumerator.isSupported(context)) {
                Camera2Enumerator(context)
            } else {
                Camera1Enumerator(true)
            }
            val deviceName = findCameraDevice(enumerator, frontCamera)
            videoCapturer = deviceName?.let { enumerator.createCapturer(it, null) }
            if (videoCapturer != null) {
                surfaceTextureHelper = SurfaceTextureHelper.create("GemixCamThread", eglBase.eglBaseContext)
                videoSource = pcFactory.createVideoSource(videoCapturer!!.isScreencast)
                videoCapturer?.initialize(surfaceTextureHelper, context.applicationContext, videoSource!!.capturerObserver)
                videoCapturer?.startCapture(640, 480, CallViewModel.VIDEO_MAX_FRAMERATE)
                videoTrack = pcFactory.createVideoTrack("gemix_video_track", videoSource).apply {
                    setEnabled(true)
                }
                videoTrack?.let { pc.addTrack(it, listOf("gemix_stream")) }
                applyVideoBitrateCap(pc)
            }
        }
    }

    private fun findCameraDevice(enumerator: CameraEnumerator, front: Boolean): String? {
        val names = enumerator.deviceNames
        if (front) {
            names.firstOrNull { enumerator.isFrontFacing(it) }?.let { return it }
        } else {
            names.firstOrNull { enumerator.isBackFacing(it) }?.let { return it }
        }
        return names.firstOrNull()
    }

    private fun applyVideoBitrateCap(pc: PeerConnection) {
        try {
            val sender = pc.senders.firstOrNull { it.track()?.kind() == "video" } ?: return
            val params = sender.parameters
            if (params.encodings.isNotEmpty()) {
                params.encodings.forEach { enc ->
                    enc.maxBitrateBps = CallViewModel.VIDEO_MAX_BITRATE
                    enc.maxFramerate = CallViewModel.VIDEO_MAX_FRAMERATE
                }
                sender.parameters = params
            }
        } catch (_: Exception) {
        }
    }

    fun createOffer(onOfferCreated: (SessionDescription) -> Unit) {
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoEnabled) "true" else "false"))
        }
        pc.createOffer(object : SdpObserverAdapter() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null) return
                pc.setLocalDescription(object : SdpObserverAdapter() {
                    override fun onSetSuccess() {
                        onOfferCreated(sdp)
                    }
                }, sdp)
            }
        }, constraints)
    }

    fun createAnswer(remoteOfferSdp: String, onAnswerCreated: (SessionDescription) -> Unit) {
        val pc = peerConnection ?: return
        val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, remoteOfferSdp)
        pc.setRemoteDescription(object : SdpObserverAdapter() {
            override fun onSetSuccess() {
                hasRemoteDescription = true
                flushPendingIceCandidates()
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoEnabled) "true" else "false"))
                }
                pc.createAnswer(object : SdpObserverAdapter() {
                    override fun onCreateSuccess(sdp: SessionDescription?) {
                        if (sdp == null) return
                        pc.setLocalDescription(object : SdpObserverAdapter() {
                            override fun onSetSuccess() {
                                onAnswerCreated(sdp)
                            }
                        }, sdp)
                    }
                }, constraints)
            }
        }, remoteDesc)
    }

    fun setRemoteAnswer(remoteAnswerSdp: String) {
        val pc = peerConnection ?: return
        val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, remoteAnswerSdp)
        pc.setRemoteDescription(object : SdpObserverAdapter() {
            override fun onSetSuccess() {
                hasRemoteDescription = true
                flushPendingIceCandidates()
            }
        }, remoteDesc)
    }

    fun addRemoteIceCandidate(candidate: IceCandidate) {
        if (!hasRemoteDescription) {
            pendingIceCandidates.add(candidate)
            return
        }
        try {
            peerConnection?.addIceCandidate(candidate)
        } catch (_: Exception) {
        }
    }

    private fun flushPendingIceCandidates() {
        val pc = peerConnection ?: return
        pendingIceCandidates.forEach { cand ->
            try {
                pc.addIceCandidate(cand)
            } catch (_: Exception) {
            }
        }
        pendingIceCandidates.clear()
    }

    fun setMuted(muted: Boolean) {
        try {
            audioTrack?.setEnabled(!muted)
        } catch (_: Exception) {
        }
    }

    fun setCameraEnabled(enabled: Boolean) {
        try {
            videoTrack?.setEnabled(enabled)
        } catch (_: Exception) {
        }
    }

    fun switchCamera(front: Boolean) {
        useFrontCamera = front
        val camCapturer = videoCapturer as? CameraVideoCapturer ?: return
        try {
            camCapturer.switchCamera(null)
        } catch (_: Exception) {
        }
    }

    fun dispose() {
        pendingIceCandidates.clear()
        hasRemoteDescription = false
        try { videoCapturer?.stopCapture() } catch (_: Exception) {}
        try { videoCapturer?.dispose() } catch (_: Exception) {}
        videoCapturer = null
        try { videoTrack?.dispose() } catch (_: Exception) {}
        videoTrack = null
        try { videoSource?.dispose() } catch (_: Exception) {}
        videoSource = null
        try { audioTrack?.dispose() } catch (_: Exception) {}
        audioTrack = null
        try { audioSource?.dispose() } catch (_: Exception) {}
        audioSource = null
        try { surfaceTextureHelper?.dispose() } catch (_: Exception) {}
        surfaceTextureHelper = null
        try { peerConnection?.close() } catch (_: Exception) {}
        try { peerConnection?.dispose() } catch (_: Exception) {}
        peerConnection = null
    }

    fun releaseFactory() {
        dispose()
        try { factory?.dispose() } catch (_: Exception) {}
        factory = null
        try { eglBase.release() } catch (_: Exception) {}
    }

    private open class SdpObserverAdapter : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
