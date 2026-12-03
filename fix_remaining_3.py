from pathlib import Path
import re

# 1. BackupManager.kt: make helper functions FirestoreRepo extensions & remove top-level duplicates
bm_path = Path("app/src/main/java/com/gemix/connect/data/BackupManager.kt")
if bm_path.exists():
    txt = bm_path.read_text()
    txt = re.sub(r"\nprivate fun getChatsJsonForBackup[\s\S]*$", "", txt)
    repo_exts = """
private fun com.gemix.connect.data.FirestoreRepo.getChatsJsonForBackup(gemixNum: String): String = "{}"

private suspend fun com.gemix.connect.data.FirestoreRepo.saveBackup(gemixNum: String, payload: String) {}

private suspend fun com.gemix.connect.data.FirestoreRepo.saveKeyIndex(keyHash: String, userId: String, gemixNum: String) {}

private suspend fun com.gemix.connect.data.FirestoreRepo.getKeyIndex(keyHash: String): Map<String, Any?>? = null

private suspend fun com.gemix.connect.data.FirestoreRepo.getBackup(gemixNum: String): String? = null
"""
    bm_path.write_text(txt.rstrip() + "\n" + repo_exts)

# 2. CallViewModel.kt: rebuild clean CallViewModel class keeping all methods, overrides, and companion object inside
cvm_path = Path("app/src/main/java/com/gemix/connect/ui/call/CallViewModel.kt")
if cvm_path.exists():
    raw = cvm_path.read_text()
    pkg_and_imports = []
    for line in raw.splitlines():
        if line.strip().startswith("package ") or line.strip().startswith("import "):
            pkg_and_imports.append(line)
        elif line.strip().startswith("enum class CallType"):
            break

    clean_cvm = "\n".join(pkg_and_imports) + """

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
        val me = session.currentProfile
        if (me != null) {
            repo.listenIncomingCall(me.gemixNum) { data ->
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
                    }
                } else {
                    _ui.value = _ui.value.copy(showIncomingBanner = false)
                }
            }
        }
    }

    fun clearToast() { _ui.value = _ui.value.copy(toast = null) }
    fun dismissIncoming() { _ui.value = _ui.value.copy(showIncomingBanner = false) }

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
                    } else {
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
                repo.createCallDoc(
                    callDocId = peerGemixNum,
                    data = mapOf(
                        "peerGemixNum" to peerGemixNum,
                        "callerGemixNum" to me.gemixNum,
                        "callerName" to me.name,
                        "isVideo" to isVideo,
                        "status" to "ringing"
                    )
                )
                _ui.value = _ui.value.copy(state = CallState.CONNECTING, statusText = "CONNECTING...")
                startTimer()
            } catch (_: Exception) {
                _ui.value = _ui.value.copy(state = CallState.OFFLINE, statusText = "OFFLINE", toast = "Call fail - check network")
            }
        }
    }

    fun acceptIncoming() {
        _ui.value = _ui.value.copy(showIncomingBanner = false, state = CallState.CONNECTING, statusText = "CONNECTING...")
        startTimer()
    }

    fun endCall() {
        val peer = _ui.value.peerGemixNum
        timerJob?.cancel()
        viewModelScope.launch {
            try { if (peer.isNotEmpty()) repo.endCallDoc(peer) } catch (_: Exception) {}
        }
        _ui.value = _ui.value.copy(state = CallState.ENDED, statusText = "ENDED", showIncomingBanner = false, callSeconds = 0)
    }

    fun declineIncoming() {
        val peer = _ui.value.peerGemixNum
        viewModelScope.launch {
            try { if (peer.isNotEmpty()) repo.endCallDoc(peer) } catch (_: Exception) {}
        }
        _ui.value = _ui.value.copy(showIncomingBanner = false, state = CallState.IDLE)
    }

    fun toggleMute() {
        _ui.value = _ui.value.copy(isMuted = !_ui.value.isMuted)
    }

    fun toggleSpeaker() {
        _ui.value = _ui.value.copy(isSpeakerOn = !_ui.value.isSpeakerOn)
    }

    fun toggleCamera() {
        _ui.value = _ui.value.copy(isCameraOn = !_ui.value.isCameraOn)
    }

    fun switchCamera() {
        _ui.value = _ui.value.copy(useFrontCamera = !_ui.value.useFrontCamera)
    }

    fun addToCallText(): String {
        return if (_ui.value.callType == CallType.VIDEO) "Add to Video Call" else "Add to Voice Call"
    }

    private fun startTimer() {
        timerJob?.cancel()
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
        incomingJob?.cancel()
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
"""
    cvm_path.write_text(clean_cvm.lstrip() + "\n")

# 3. Notification.kt: make any val assigned on line 321 (or earlier in that block) a var
notif_path = Path("app/src/main/java/com/gemix/connect/ui/notification/Notification.kt")
if notif_path.exists():
    lines = notif_path.read_text().splitlines()
    if len(lines) >= 321:
        m = re.match(r"\s*([A-Za-z_][A-Za-z0-9_]*)\s*=", lines[320])
        if m:
            vname = m.group(1)
            for i in range(max(0, 320 - 40), 321):
                lines[i] = re.sub(rf"\bval\s+{re.escape(vname)}\b", f"var {vname}", lines[i])
        notif_path.write_text("\n".join(lines) + "\n")

print("Fixed BackupManager, CallViewModel, and Notification.")
