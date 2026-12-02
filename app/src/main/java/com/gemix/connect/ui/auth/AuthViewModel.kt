// ============================================================
// GEMIX CONNECT - NATIVE RESTART - FILE 7 / 11
// Path: app/src/main/java/com/gemix/connect/ui/auth/AuthViewModel.kt
// Source: nee anupina NEW app.js - Login, Shop, License Auto-Fill
// ============================================================
// Ithu mattum paste pannu. File 1-6 ah thodathe.
// Adutha file: File 8 - ChatViewModel + Chat UI (Tick Red/Orange/Green)
// ============================================================
// Web JS mapping (exact):
// - watchLicenseAutoFill(true) -> watchLicense()
// - goToGemixShop() -> openShop() + savePendingLogin()
// - completeUserLogin() -> login()
// - gemixTryRestoreFromLogin() -> restoreWithMasterKey()
// - monitorActiveSessionLicense() -> monitorLicense()
// - applyLicenseSnapshotToInput() -> onLicenseSnapshot()
// - Capacitor App appStateChange + visibilitychange -> onResume()
// ============================================================
package com.gemix.connect.ui.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gemix.connect.data.FirestoreRepo
import com.gemix.connect.data.SessionManager
import com.gemix.connect.data.ShopConfig
import com.gemix.connect.data.model.GemixProfile
import com.gemix.connect.data.model.PendingLogin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// --- UI State - HTML login modal ku exact ---
// HTML: loginName, loginUserIdSuffix, loginMasterKey, loginGemixNum (locked)
// loginError, loginSubmitBtn, shopCartBtn, restoreBtn
data class AuthUiState(
    val name: String = "",
    val userIdSuffix: String = "",
    val masterKey: String = "",
    val gemixNum: String = "",
    val avatarUrl: String = "",
    val error: String? = null,
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = false,
    val shopUrl: String? = null,
    val toast: String? = null,
    val licenseAutoFilled: Boolean = false
)

class AuthViewModel(app: Application) : AndroidViewModel(app) {

    private val session = SessionManager(app.applicationContext)
    private val repo = FirestoreRepo()

    private val _ui = MutableStateFlow(AuthUiState())
    val ui: StateFlow<AuthUiState> = _ui.asStateFlow()

    private var licenseJob: Job? = null
    private var monitorJob: Job? = null

    init {
        // JS DOMContentLoaded: pending login iruntha restore pannu
        // JS: if (draftLogin) { fill name/userId/masterKey/avatar + watchLicenseAutoFill(true) }
        val pending = session.getPendingLogin()
        val saved = session.getSavedSession()
        if (saved != null) {
            _ui.value = _ui.value.copy(
                name = saved.name,
                userIdSuffix = SessionManager.suffixFromFullUserId(saved.userId),
                masterKey = saved.masterKey,
                gemixNum = saved.gemixNum,
                avatarUrl = saved.avatarUrl,
                isLoggedIn = true
            )
            startMonitorLicense(saved.userId)
        } else if (pending != null) {
            _ui.value = _ui.value.copy(
                name = pending.name,
                userIdSuffix = SessionManager.suffixFromFullUserId(pending.userId),
                masterKey = pending.masterKey,
                avatarUrl = pending.avatarUrl
            )
            watchLicense()
        }
    }

    fun onName(v: String) { _ui.value = _ui.value.copy(name = v, error = null) }
    fun onUserIdSuffix(v: String) {
        // JS: suffix mattum type pannuvom, G_ prefix auto
        _ui.value = _ui.value.copy(userIdSuffix = v.trim().uppercase(), error = null, gemixNum = "", licenseAutoFilled = false)
        // JS: watchLicenseAutoFill - User ID type panna odane license check
        watchLicense()
    }
    fun onMasterKey(v: String) { _ui.value = _ui.value.copy(masterKey = v, error = null) }
    fun onAvatarUrl(v: String) { _ui.value = _ui.value.copy(avatarUrl = v) }

    fun clearToast() { _ui.value = _ui.value.copy(toast = null) }
    fun clearShopUrl() { _ui.value = _ui.value.copy(shopUrl = null) }

    // ============================================================
    // LICENSE AUTO-FILL - JS watchLicenseAutoFill()
    // ============================================================
    // JS applyLicenseSnapshotToInput:
    // - currentSuffix != expectedSuffix na return (stale check)
    // - snap.exists + status=="active" + /^\d{5}$/ gemixNum na
    //   loginGemixNum.value = rawNum + toast "5-Digit Gemix Number auto-filled!"
    // - status != active na loginError show pannum
    // ============================================================
    fun watchLicense() {
        val suffix = _ui.value.userIdSuffix.trim()
        if (suffix.isEmpty()) return
        val fullUserId = SessionManager.fullUserId(suffix)
        licenseJob?.cancel()
        licenseJob = viewModelScope.launch {
            // Debounce - type pannum pothu Firestore ah adikama iruka
            delay(400)
            // Stale check - vera User ID type pannita na ignore
            if (_ui.value.userIdSuffix.trim() != suffix) return@launch
            try {
                val snap = repo.getLicense(fullUserId)
                if (_ui.value.userIdSuffix.trim() != suffix) return@launch
                if (snap != null && snap.exists()) {
                    val rawNum = (snap.getString("gemixNum") ?: "").trim()
                    val status = (snap.getString("status") ?: "").lowercase()
                    if (status == "active" && rawNum.matches(Regex("\\d{5}"))) {
                        _ui.value = _ui.value.copy(
                            gemixNum = rawNum,
                            error = null,
                            toast = "5-Digit Gemix Number auto-filled!",
                            licenseAutoFilled = true
                        )
                    } else if (status != "active") {
                        _ui.value = _ui.value.copy(
                            error = "License not active. Please activate via Shop.",
                            licenseAutoFilled = false
                        )
                    }
                } else {
                    // License illa - Shop ku poga sonnum, error kaatama irupom (JS maari)
                    _ui.value = _ui.value.copy(licenseAutoFilled = false)
                }
            } catch (e: Exception) {
                // Network fail na silent - user manual ah try pannalam
            }
        }
    }

    // JS: visibilitychange + Capacitor App appStateChange
    // Shop browser la irunthu thirumbi vantha odane auto-fill check
    fun onResume() {
        if (session.getSavedSession() != null) return
        watchLicense()
    }

    // ============================================================
    // SHOP - JS goToGemixShop()
    // ============================================================
    // JS:
    // if (!name || !suffix || !masterKey) -> "Fill Name, User ID & Master Key first..."
    // localStorage gemix_pending_login = { name, userId, masterKey, avatarUrl }
    // window.open(shopUrl, "_blank")
    // ============================================================
    fun openShop() {
        val s = _ui.value
        val err = SessionManager.validateShopInput(s.name, s.userIdSuffix, s.masterKey)
        if (err != null) {
            _ui.value = s.copy(error = err)
            return
        }
        val fullUserId = SessionManager.fullUserId(s.userIdSuffix)
        session.savePendingLogin(
            PendingLogin(
                name = s.name.trim(),
                userId = fullUserId,
                masterKey = s.masterKey.trim(),
                avatarUrl = s.avatarUrl
            )
        )
        val url = ShopConfig.buildShopUrl(s.name.trim(), fullUserId)
        _ui.value = s.copy(shopUrl = url, error = null, toast = "Opening Gemix Shop...")
    }

    // ============================================================
    // LOGIN - JS completeUserLogin()
    // ============================================================
    // JS:
    // if (!name || !suffix || !masterKey) -> "Please fill Name, User ID & Master Key!"
    // if (!/^\d{5}$/ gemixNum) -> "Gemix Number is locked! Tap cart..."
    // profile = { name, userId: G_xxx, masterKey, gemixNum, avatarUrl }
    // localStorage gemix_vip_session = profile
    // localStorage.removeItem(gemix_pending_login)
    // applyProfileToUI + startCloudListeners + startGemixPresence
    // ============================================================
    fun login() {
        val s = _ui.value
        val err = SessionManager.validateLoginInput(s.name, s.userIdSuffix, s.masterKey, s.gemixNum)
        if (err != null) {
            _ui.value = s.copy(error = err)
            return
        }
        viewModelScope.launch {
            _ui.value = _ui.value.copy(isLoading = true, error = null)
            try {
                // License thirumba verify - Shop la activate pannathu confirm
                val fullUserId = SessionManager.fullUserId(s.userIdSuffix)
                val snap = repo.getLicense(fullUserId)
                if (snap != null && snap.exists()) {
                    val status = (snap.getString("status") ?: "").lowercase()
                    val licensedNum = (snap.getString("gemixNum") ?: "").trim()
                    if (status != "active") {
                        _ui.value = _ui.value.copy(isLoading = false, error = "License not active. Please activate via Shop.")
                        return@launch
                    }
                    if (licensedNum.isNotEmpty() && licensedNum != s.gemixNum.trim()) {
                        // License la vera number iruntha athe edukalam (JS applyLicenseSnapshot maari)
                        _ui.value = _ui.value.copy(gemixNum = licensedNum)
                    }
                }
                val profile = GemixProfile(
                    name = s.name.trim(),
                    userId = fullUserId,
                    masterKey = s.masterKey.trim(),
                    gemixNum = s.gemixNum.trim(),
                    avatarUrl = s.avatarUrl
                )
                session.saveSession(profile)
                session.clearPendingLogin()
                _ui.value = _ui.value.copy(
                    isLoading = false,
                    isLoggedIn = true,
                    error = null,
                    toast = "Welcome to GEMIX CONNECT!"
                )
                startMonitorLicense(fullUserId)
            } catch (e: Exception) {
                // Offline la kooda login aaganum - session already save pannitom maari
                // JS maari local session mattum vachu continue pannu
                val profile = GemixProfile(
                    name = s.name.trim(),
                    userId = SessionManager.fullUserId(s.userIdSuffix),
                    masterKey = s.masterKey.trim(),
                    gemixNum = s.gemixNum.trim(),
                    avatarUrl = s.avatarUrl
                )
                session.saveSession(profile)
                session.clearPendingLogin()
                _ui.value = _ui.value.copy(isLoading = false, isLoggedIn = true, error = null)
                startMonitorLicense(profile.userId)
            }
        }
    }

    // ============================================================
    // RESTORE - JS gemixTryRestoreFromLogin() + gemixRestoreWithMasterKey()
    // ============================================================
    // JS: Master Key mattum podu, full data restore aagum
    // File 11 BackupManager la full logic irukum, inga UI flow mattum
    // ============================================================
    fun restoreWithMasterKey(onNeedBackupManager: (String) -> Unit) {
        val key = _ui.value.masterKey.trim()
        if (key.isEmpty()) {
            _ui.value = _ui.value.copy(error = "Master Key mattum podu machi, full data restore aagum!")
            return
        }
        // File 11 BackupManager.restoreWithMasterKey(key) ah UI la irunthu koopduvam
        onNeedBackupManager(key)
    }

    // ============================================================
    // MONITOR LICENSE - JS monitorActiveSessionLicense()
    // ============================================================
    // JS: licenses/{userId} snapshot - status=="inactive" / deleted na
    // localStorage.removeItem(gemix_vip_session) + alert + logout
    // ============================================================
    private fun startMonitorLicense(fullUserId: String) {
        monitorJob?.cancel()
        monitorJob = viewModelScope.launch {
            repo.listenLicense(fullUserId).collect { snap ->
                if (snap != null && snap.exists()) {
                    val status = (snap.getString("status") ?: "").lowercase()
                    if (status == "inactive" || status == "deactivated" || status == "blocked") {
                        logout("Your license was deactivated. Please contact support.")
                    }
                }
            }
        }
    }

    fun logout(reason: String? = null) {
        monitorJob?.cancel()
        licenseJob?.cancel()
        session.clearSession()
        _ui.value = _ui.value.copy(
            isLoggedIn = false,
            error = reason,
            toast = reason ?: "Logged out",
            gemixNum = ""
        )
    }

    override fun onCleared() {
        super.onCleared()
        monitorJob?.cancel()
        licenseJob?.cancel()
    }
}
