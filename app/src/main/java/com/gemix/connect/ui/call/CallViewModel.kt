package com.gemix.connect.ui.call

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gemix.connect.data.FirestoreRepo
import com.gemix.connect.data.SessionManager
import com.gemix.connect.webrtc.WebRtcManager
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import org.webrtc.IceCandidate
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

enum class CallType { AUDIO, VIDEO }
enum class CallState { IDLE, CHECKING, RINGING, OFFLINE, CONNECTING, CONNECTED, ENDED }

data class CallUiState(
    val peerGemixNum: String = "",
    val peerName: String = "",
    val callType: CallType = CallType.AUDIO,
    val state: CallState = CallState.IDLE,
    val statusText: String = "",
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isCameraOn: Boolean = true,
    val useFrontCamera: Boolean = true,
    val callSeconds: Long = 0,
    val incomingCallerName: String = "",
    val incomingIsVideo: Boolean = false,
    val showIncomingBanner: Boolean = false,
    val remoteVideoActive: Boolean = false,
    val toast: String? = null
)

class CallViewModel(app: Application) : AndroidViewModel(app) {
    private val session = SessionManager(app.applicationContext)
    private val repo = FirestoreRepo()
    private val _ui = MutableStateFlow(CallUiState())
    val ui: StateFlow<CallUiState> = _ui.asStateFlow()

    private var timerJob: Job? = null
    private var incomingListener: ListenerRegistration? = null
    private var outgoingCallListener: ListenerRegistration? = null
    private var iceListener: ListenerRegistration? = null
    private var activeCallDocId: String = ""
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var isAnswerApplied = false

    private val rtcManager: WebRtcManager by lazy {
        WebRtcManager(
            context = app.applicationContext,
            onIceCandidate = { cand ->
                val docId = activeCallDocId
                if (docId.isNotEmpty()) {
                    val role = if (_ui.value.showIncomingBanner || _ui.value.state == CallState.CONNECTING && _ui.value.incomingCallerName.isNotEmpty()) {
                        "callee"
                    } else {
                        "caller"
                    }
                    viewModelScope.launch {
                        repo.addIceCandidate(
                            callDocId = docId,
                            role = role,
                            candidateData = mapOf(
                                "sdpMid" to cand.sdpMid,
                                "sdpMLineIndex" to cand.sdpMLineIndex,
                                "candidate" to cand.sdp
                            )
                        )
                    }
                }
            },
            onRemoteVideoTrack = { track ->
                attachRemoteVideo(track)
            },
            onConnectionConnected = {
                _ui.value = _ui.value.copy(state = CallState.CONNECTED, statusText = "CONNECTED")
                startTimer()
            },
            onConnectionClosed = {
                if (_ui.value.state != CallState.IDLE && _ui.value.state != CallState.ENDED) {
                    endCall()
                }
            }
        )
    }

    init {
        val me = session.currentProfile
        if (me != null && me.gemixNum.isNotEmpty()) {
            incomingListener = repo.listenCallDoc(me.gemixNum) { data ->
                if (data == null) {
                    if (_ui.value.showIncomingBanner) {
                        _ui.value = _ui.value.copy(showIncomingBanner = false, state = CallState.IDLE)
                    }
                    return@listenCallDoc
                }
                val status = data["status"] as? String ?: ""
                val callerNum = data["callerGemixNum"] as? String ?: ""
                if (status == "ringing" && callerNum.isNotEmpty() && callerNum != me.gemixNum) {
                    _ui.value = _ui.value.copy(
                        showIncomingBanner = true,
                        incomingCallerName = data["callerName"] as? String ?: "Incoming Call",
                        incomingIsVideo = data["isVideo"] as? Boolean ?: false,
                        peerGemixNum = callerNum,
                        peerName = data["callerName"] as? String ?: "",
                        callType = if (data["isVideo"] as? Boolean == true) CallType.VIDEO else CallType.AUDIO
                    )
                } else if (status == "ended" && _ui.value.showIncomingBanner) {
                    _ui.value = _ui.value.copy(showIncomingBanner = false, state = CallState.IDLE)
                }
            }
        }
    }

    fun clearToast() { _ui.value = _ui.value.copy(toast = null) }
    fun dismissIncoming() { _ui.value = _ui.value.copy(showIncomingBanner = false) }

    fun bindRemoteRenderer(renderer: SurfaceViewRenderer?) {
        if (remoteRenderer === renderer) return
        remoteVideoTrack?.let { track ->
            try { remoteRenderer?.let { track.removeSink(it) } } catch (_: Exception) {}
        }
        remoteRenderer = renderer
        if (renderer != null) {
            rtcManager.initRenderer(renderer, isLocal = false)
            remoteVideoTrack?.let { track ->
                try { track.addSink(renderer) } catch (_: Exception) {}
            }
        }
    }

    private fun attachRemoteVideo(track: VideoTrack?) {
        remoteVideoTrack?.let { prev ->
            try { remoteRenderer?.let { prev.removeSink(it) } } catch (_: Exception) {}
        }
        remoteVideoTrack = track
        if (track != null) {
            try { remoteRenderer?.let { track.addSink(it) } } catch (_: Exception) {}
            _ui.value = _ui.value.copy(remoteVideoActive = true)
        } else {
            _ui.value = _ui.value.copy(remoteVideoActive = false)
        }
    }

    fun startCall(peerGemixNum: String, peerName: String, isVideo: Boolean) {
        val me = session.currentProfile ?: run {
            _ui.value = _ui.value.copy(toast = "Login pannu Machi!")
            return
        }
        isAnswerApplied = false
        activeCallDocId = peerGemixNum
        _ui.value = _ui.value.copy(
            peerGemixNum = peerGemixNum,
            peerName = peerName,
            callType = if (isVideo) CallType.VIDEO else CallType.AUDIO,
            state = CallState.CHECKING,
            statusText = "Checking status...",
            isCameraOn = isVideo,
            remoteVideoActive = false
        )
        viewModelScope.launch {
            try {
                val peerOnline = repo.checkPeerOnlineOnce(peerGemixNum)
                if (!peerOnline) {
                    _ui.value = _ui.value.copy(state = CallState.OFFLINE, statusText = "OFFLINE")
                    repo.saveMissedCall(peerGemixNum, me.gemixNum, me.name, isVideo)
                    _ui.value = _ui.value.copy(toast = "User is offline - Missed call saved")
                    return@launch
                }

                _ui.value = _ui.value.copy(state = CallState.RINGING, statusText = "RINGING")
                rtcManager.startCallSession(isVideo = isVideo, frontCamera = _ui.value.useFrontCamera)
                observeIceCandidates(callDocId = peerGemixNum, remoteRole = "callee")
                observeOutgoingCallUpdates(peerGemixNum)

                rtcManager.createOffer { offerSdp ->
                    viewModelScope.launch {
                        repo.createCallDoc(
                            callDocId = peerGemixNum,
                            data = mapOf(
                                "peerGemixNum" to peerGemixNum,
                                "callerGemixNum" to me.gemixNum,
                                "callerName" to me.name,
                                "isVideo" to isVideo,
                                "status" to "ringing",
                                "offerSdp" to offerSdp.description
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                _ui.value = _ui.value.copy(state = CallState.OFFLINE, statusText = "OFFLINE", toast = "Call fail - check network")
            }
        }
    }

    private fun observeOutgoingCallUpdates(callDocId: String) {
        outgoingCallListener?.remove()
        outgoingCallListener = repo.listenCallDoc(callDocId) { data ->
            if (data == null) {
                endCall()
                return@listenCallDoc
            }
            val status = data["status"] as? String ?: ""
            val answerSdp = data["answerSdp"] as? String
            if (!answerSdp.isNullOrBlank() && !isAnswerApplied) {
                isAnswerApplied = true
                rtcManager.setRemoteAnswer(answerSdp)
                _ui.value = _ui.value.copy(state = CallState.CONNECTING, statusText = "CONNECTING...")
                startTimer()
            }
            if (status == "ended" || status == "declined") {
                endCall()
            }
        }
    }

    fun acceptIncoming() {
        val me = session.currentProfile ?: return
        val docId = me.gemixNum
        if (docId.isEmpty()) return
        activeCallDocId = docId
        isAnswerApplied = false
        val isVideo = _ui.value.incomingIsVideo
        _ui.value = _ui.value.copy(
            showIncomingBanner = false,
            callType = if (isVideo) CallType.VIDEO else CallType.AUDIO,
            state = CallState.CONNECTING,
            statusText = "CONNECTING..."
        )
        viewModelScope.launch {
            rtcManager.startCallSession(isVideo = isVideo, frontCamera = _ui.value.useFrontCamera)
            observeIceCandidates(callDocId = docId, remoteRole = "caller")
            val snapData = repo.getCallDocOnce(docId)
            val offerSdp = snapData?.get("offerSdp") as? String
            if (!offerSdp.isNullOrBlank()) {
                rtcManager.createAnswer(offerSdp) { answerSdp ->
                    viewModelScope.launch {
                        repo.updateCallDoc(
                            callDocId = docId,
                            data = mapOf(
                                "status" to "accepted",
                                "answerSdp" to answerSdp.description
                            )
                        )
                        startTimer()
                    }
                }
            } else {
                repo.updateCallDoc(docId, mapOf("status" to "accepted"))
                startTimer()
            }
        }
    }

    private fun observeIceCandidates(callDocId: String, remoteRole: String) {
        iceListener?.remove()
        iceListener = repo.listenIceCandidates(callDocId, remoteRole) { raw ->
            val sdpMid = raw["sdpMid"] as? String ?: return@listenIceCandidates
            val sdp = raw["candidate"] as? String ?: return@listenIceCandidates
            val idx = (raw["sdpMLineIndex"] as? Number)?.toInt() ?: 0
            rtcManager.addRemoteIceCandidate(IceCandidate(sdpMid, idx, sdp))
        }
    }

    fun endCall() {
        val docId = activeCallDocId.ifEmpty { _ui.value.peerGemixNum }
        timerJob?.cancel()
        outgoingCallListener?.remove()
        outgoingCallListener = null
        iceListener?.remove()
        iceListener = null
        attachRemoteVideo(null)
        rtcManager.dispose()
        activeCallDocId = ""
        isAnswerApplied = false
        viewModelScope.launch {
            try { if (docId.isNotEmpty()) repo.deleteCallDoc(docId) } catch (_: Exception) {}
        }
        _ui.value = _ui.value.copy(
            state = CallState.ENDED,
            statusText = "ENDED",
            showIncomingBanner = false,
            callSeconds = 0,
            remoteVideoActive = false
        )
    }

    fun declineIncoming() {
        val me = session.currentProfile
        val docId = me?.gemixNum ?: _ui.value.peerGemixNum
        iceListener?.remove()
        iceListener = null
        rtcManager.dispose()
        viewModelScope.launch {
            try { if (!docId.isNullOrEmpty()) repo.deleteCallDoc(docId) } catch (_: Exception) {}
        }
        _ui.value = _ui.value.copy(showIncomingBanner = false, state = CallState.IDLE)
    }

    fun toggleMute() {
        val next = !_ui.value.isMuted
        rtcManager.setMuted(next)
        _ui.value = _ui.value.copy(isMuted = next)
    }

    fun toggleSpeaker() {
        _ui.value = _ui.value.copy(isSpeakerOn = !_ui.value.isSpeakerOn)
    }

    fun toggleCamera() {
        val next = !_ui.value.isCameraOn
        rtcManager.setCameraEnabled(next)
        _ui.value = _ui.value.copy(isCameraOn = next)
    }

    fun switchCamera() {
        val nextFront = !_ui.value.useFrontCamera
        rtcManager.switchCamera(nextFront)
        _ui.value = _ui.value.copy(useFrontCamera = nextFront)
    }

    fun addToCallText(): String {
        return if (_ui.value.callType == CallType.VIDEO) "Add to Video Call" else "Add to Voice Call"
    }

    private fun startTimer() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            var secCount = 0L
            while (true) {
                delay(1000)
                secCount++
                _ui.value = _ui.value.copy(callSeconds = secCount)
            }
        }
    }

    fun formattedTimer(): String {
        val s = _ui.value.callSeconds
        val m = s / 60
        val sec = s % 60
        return "%02d:%02d".format(m, sec)
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        incomingListener?.remove()
        outgoingCallListener?.remove()
        iceListener?.remove()
        rtcManager.releaseFactory()
    }

    companion object {
        const val VIDEO_MAX_BITRATE = 550000
        const val VIDEO_MAX_FRAMERATE = 24
        val STUN_URLS = listOf(
            "stun:stun1.l.google.com:19302",
            "stun:stun2.l.google.com:19302",
            "stun:stun.relay.metered.ca:80"
        )
        const val TURN_URL = "turn:global.relay.metered.ca:80"
        const val CALLER_TUNE_INTERVAL_MS = 1800L
    }
}
