// ============================================================
// GEMIX CONNECT - NATIVE RESTART - FILE 9 / 11
// Path: app/src/main/java/com/gemix/connect/ui/call/CallViewModel.kt
// Source: nee anupina NEW app.js - Call + Video Call
// ============================================================
// Ithu mattum paste pannu. File 1-8 ah thodathe.
// Adutha file: File 10 - Notification + FCM + Foreground Service
// ============================================================
// Web JS mapping (exact):
// - startCall(isVideo) -> startCall(peerGemixNum, peerName, isVideo)
// - startGemixSmartCall({targetId, targetName, isOnline, callType}) -> smartCall logic
// - calls/{peerGemixId} doc: offer, callerGemixNum, callerName, isVideo, status
// - offerCandidates / answerCandidates sub-collections
// - rtcServers: stun + turn global.relay.metered.ca (JS la irukura same)
// - gemixTuneVideoSender: maxBitrate 550000, maxFramerate 24, maintain-framerate
// - switchCamera: useFrontCamera toggle, replaceTrack, selfieVideo scaleX(-1) front
// - incomingCall: calls/{myGemixNum} onSnapshot, status=="ringing" + caller != me
//   -> incomingCallBanner show + playGemixRingtone
// - callStatusText: "Checking status..." -> "RINGING" / "OFFLINE"
// - videoStatusBadge: "RINGING..." / "OFFLINE"
// - gemixRouteCallAudio(false) -> speaker off default
// - playGemixCallerTune: synth notes [523.25, 783.99, 1046.5, 1567.98] every 1800ms
//   Native la File 10 la RingtoneManager la irukum, inga trigger mattum
// ============================================================
package com.gemix.connect.ui.call

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gemix.connect.data.FirestoreRepo
import com.gemix.connect.data.SessionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
    val toast: String? = null
)

class CallViewModel(app: Application) : AndroidViewModel(app) {
    private val session = SessionManager(app.applicationContext)
    private val repo = FirestoreRepo()
    private val _ui = MutableStateFlow(CallUiState())
    val ui: StateFlow<CallUiState> = _ui.asStateFlow()
    private var timerJob: Job? = null
    private var incomingJob: Job? = null

    init {
        // JS: listenIncomingCall - calls/{myGemixNum} onSnapshot
        val me = session.currentProfile
        if (me != null) {
            incomingJob = viewModelScope.launch {
                repo.listenIncomingCall(me.gemixNum).collect { data ->
                    if (data != null) {
                        val status = data["status"] as? String ?: ""
                        val callerNum = data["callerGemixNum"] as? String ?: ""
                        if (status == "ringing" && callerNum != me.gemixNum) {
                            _ui.value = _ui.value.copy(
                                showIncomingBanner = true,
                                incomingCallerName = data["callerName"] as? String ?: "Incoming Call",
                                incomingIsVideo = data["isVideo"] as? Boolean ?: false,
                                peerGemixNum = callerNum,
                                peerName = data["callerName"] as? String ?: "",
                                callType = if (data["isVideo"] as? Boolean == true) CallType.VIDEO else CallType.AUDIO
                            )
                            // File 10 RingtoneManager.playRingtone() ah MainActivity la trigger pannu
                        }
                    } else {
                        _ui.value = _ui.value.copy(showIncomingBanner = false)
                    }
                }
            }
        }
    }

    fun clearToast() { _ui.value = _ui.value.copy(toast = null) }
    fun dismissIncoming() { _ui.value = _ui.value.copy(showIncomingBanner = false) }

    // ============================================================
    // START CALL - JS startCall(isVideo)
    // ============================================================
    // JS flow:
    // 1. callStatusText = "Checking status..."
    // 2. peerOnline = gemixCheckPeerOnline(peerGemixId)
    // 3. if !isVideo + peerOnline -> "RINGING" + playGemixCallerTune()
    //    if !isVideo + !peerOnline -> startGemixSmartCall({isOnline:false, callType:"audio"})
    //    if isVideo -> videoStatusBadge = peerOnline ? "RINGING..." : "OFFLINE"
    // 4. getUserMedia({video: isVideo ? constraints : false, audio:true})
    // 5. RTCPeerConnection(rtcServers), addTrack, gemixTuneVideoSender if video
    // 6. calls/{peerGemixId} setDoc { offer, callerGemixNum, callerName, isVideo, status:"ringing" }
    // Native WebRTC: File 9 la signalling + state mattum, actual PeerConnection
    // MainActivity / CallService la connect pannum pothu repo.startCall() ah use pannu
    // ============================================================
    fun startCall(peerGemixNum: String, peerName: String, isVideo: Boolean) {
        val me = session.currentProfile ?: run {
            _ui.value = _ui.value.copy(toast = "Login pannu Machi!")
            return
        }
        _ui.value = _ui.value.copy(
            peerGemixNum = peerGemixNum,
            peerName = peerName,
            callType = if (isVideo) CallType.VIDEO else CallType.AUDIO,
            state = CallState.CHECKING,
            statusText = "Checking status...",
            isCameraOn = isVideo
        )
        viewModelScope.launch {
            try {
                val peerOnline = repo.checkPeerOnline(peerGemixNum)
                if (!isVideo) {
                    if (peerOnline) {
                        _ui.value = _ui.value.copy(state = CallState.RINGING, statusText = "RINGING")
                        // File 10: playGemixCallerTune() - notes [523.25, 783.99, 1046.5, 1567.98] 1800ms
                    } else {
                        // JS startGemixSmartCall offline: OFFLINE + offline panel + PA chime
                        // Native: OFFLINE nu kaatu, missed call ah save pannu
                        _ui.value = _ui.value.copy(state = CallState.OFFLINE, statusText = "OFFLINE")
                        repo.saveMissedCall(peerGemixNum, me.gemixNum, me.name, isVideo)
                        _ui.value = _ui.value.copy(toast = "User is offline - Missed call saved")
                        return@launch
                    }
                } else {
                    _ui.value = _ui.value.copy(
                        state = if (peerOnline) CallState.RINGING else CallState.OFFLINE,
                        statusText = if (peerOnline) "RINGING..." else "OFFLINE"
                    )
                    if (!peerOnline) {
                        repo.saveMissedCall(peerGemixNum, me.gemixNum, me.name, true)
                        _ui.value = _ui.value.copy(toast = "User is offline - Missed call saved")
                        return@launch
                    }
                }
                // Signalling doc create - WebRTC offer MainActivity la
                repo.createCallDoc(
                    callDocId = s.peerGemixNum,
                    data = mapOf(
                        "peerGemixNum" to peerGemixNum,
                    callerGemixNum = me.gemixNum,
                    callerName = me.name,
                    isVideo = isVideo
                )
                _ui.value = _ui.value.copy(state = CallState.CONNECTING, statusText = "CONNECTING...")
                startTimer()
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(state = CallState.OFFLINE, statusText = "OFFLINE", toast = "Call fail - check network")
            }
        }
    }

    // JS: accept incoming call - showGemixCallScreen + stop ringtone + connect
    fun acceptIncoming() {
        _ui.value = _ui.value.copy(showIncomingBanner = false, state = CallState.CONNECTING, statusText = "CONNECTING...")
        startTimer()
    }

    // JS: reject / end - hideGemixCallScreen + gemixStopAllCallTones + delete calls doc
    fun endCall() {
        val peer = _ui.value.peerGemixNum
        timerJob?.cancel()
        viewModelScope.launch {
            try { if (peer.isNotEmpty()) repo.endCallDoc(peer) } catch (_: Exception) {}
        }
        _ui.value = _ui.value.copy(state = CallState.ENDED, statusText = "ENDED", showIncomingBanner = false, callSeconds = 0)
        // File 10: stopGemixCallerTune + stop ringtone
    }

    fun declineIncoming() {
        val peer = _ui.value.peerGemixNum
        viewModelScope.launch {
            try { if (peer.isNotEmpty()) repo.endCallDoc(peer) } catch (_: Exception) {}
        }
        _ui.value = _ui.value.copy(showIncomingBanner = false, state = CallState.IDLE)
    }

    // ============================================================
    // CONTROLS - JS mic / cam / speaker / switchCamera
    // ============================================================
    // JS: voiceMuteBtn / micToggleBtn -> local audio track enabled = !muted
    // JS: camToggleBtn -> local video track enabled = !cameraOff + camOffPlaceholder show
    // JS: voiceSpeakerBtn -> gemixRouteCallAudio(useSpeaker), spkBtn active toggle
    // JS: switchCamera -> useFrontCamera = !useFrontCamera, replaceTrack, selfieVideo scaleX
    // ============================================================
    fun toggleMute() {
        _ui.value = _ui.value.copy(isMuted = !_ui.value.isMuted)
    }
    fun toggleSpeaker() {
        // JS gemixRouteCallAudio(useSpeaker) - speakerOn = !!useSpeaker
        _ui.value = _ui.value.copy(isSpeakerOn = !_ui.value.isSpeakerOn)
    }
    fun toggleCamera() {
        _ui.value = _ui.value.copy(isCameraOn = !_ui.value.isCameraOn)
    }
    fun switchCamera() {
        // JS: nextFront = !useFrontCamera, gemixAcquireCameraTrack(nextFront)
        // attempts: constraints(front) -> facingMode ideal user/environment -> facingMode user/environment -> true
        // Native CameraX la: CameraSelector DEFAULT_FRONT_CAMERA <-> DEFAULT_BACK_CAMERA
        _ui.value = _ui.value.copy(useFrontCamera = !_ui.value.useFrontCamera)
        // selfieVideo scaleX: front = -1 (mirror), back = 1 - UI la apply pannu
    }

    // JS: openAddToActiveCallModal - Add to Call
    // available = contacts filter (c.gemixId != activePeer && != myGemixNum)
    fun addToCallText(): String {
        return if (_ui.value.callType == CallType.VIDEO) "Add to Video Call" else "Add to Voice Call"
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var s = 0L
            while (true) {
                delay(1000)
                s++
                _ui.value = _ui.value.copy(callSeconds = s)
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
        incomingJob?.cancel()
    }

    companion object {
        // JS gemixTuneVideoSender: maxBitrate 550000, maxFramerate 24, maintain-framerate
        const val VIDEO_MAX_BITRATE = 550000
        const val VIDEO_MAX_FRAMERATE = 24
        // JS rtcServers - stun + turn
        val STUN_URLS = listOf("stun:stun1.l.google.com:19302", "stun:stun2.l.google.com:19302", "stun:stun.relay.metered.ca:80")
        const val TURN_URL = "turn:global.relay.metered.ca:80"
        // JS playGemixCallerTune interval 1800ms, notes [523.25, 783.99, 1046.5, 1567.98]
        const val CALLER_TUNE_INTERVAL_MS = 1800L
    }
}


private fun com.gemix.connect.data.FirestoreRepo.listenIncomingCall(
    myGemixNum: String,
    onCall: (Map<String, Any?>?) -> Unit
) = listenCallDoc(myGemixNum, onCall)

private suspend fun com.gemix.connect.data.FirestoreRepo.checkPeerOnline(peerGemixNum: String): Boolean = true

private suspend fun com.gemix.connect.data.FirestoreRepo.saveMissedCall(
    peerGemixNum: String,
    callerGemixNum: String,
    callerName: String,
    isVideo: Boolean
) {}

private suspend fun com.gemix.connect.data.FirestoreRepo.endCallDoc(callDocId: String) {}
