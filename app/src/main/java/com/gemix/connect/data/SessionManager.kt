// ============================================================
// GEMIX CONNECT - NATIVE RESTART - FILE 6 / 11
// Path: app/src/main/java/com/gemix/connect/data/SessionManager.kt
// Source: nee anupina NEW app.js - exact session keys / Shop flow
// ============================================================
// Ithu mattum paste pannu. File 1-5 ah thodathe.
// Adutha file: ui/auth/AuthViewModel.kt (Login + Shop + License)
// ============================================================
// MUKKIYAM: localStorage key names ah maatha koodathu.
// Web la enna key iruko, athe thaan Native la (SharedPreferences la).
// ============================================================
// Web JS:
// localStorage gemix_vip_session = JSON(myProfile)
// localStorage gemix_pending_login = { name, userId, masterKey, avatarUrl }
// localStorage gemix_last_backup = ISO date
// Shop URL: https://gemix-shop.web.app/?name=..&userId=..
// ============================================================
package com.gemix.connect.data

import android.content.Context
import android.content.SharedPreferences
import com.gemix.connect.data.model.GemixProfile
import com.gemix.connect.data.model.PendingLogin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.net.URLEncoder

// --- SharedPreferences keys - Web localStorage keys ku exact match ---
private const val PREFS_NAME = "gemix_prefs"
private const val KEY_VIP_SESSION = "gemix_vip_session"
private const val KEY_PENDING_LOGIN = "gemix_pending_login"
private const val KEY_LAST_BACKUP = "gemix_last_backup"
private const val KEY_CUSTOM_RINGTONE = "gemix_custom_ringtone"
private const val KEY_CUSTOM_RINGTONE_NAME = "gemix_custom_ringtone_name"

object ShopConfig {
    const val SHOP_BASE_URL = "https://gemix-shop.web.app/"
    // JS: shopUrl = `https://gemix-shop.web.app/?name=${encodeURIComponent(name)}&userId=${encodeURIComponent(fullUserId)}`
    fun buildShopUrl(name: String, fullUserId: String): String {
        val encName = URLEncoder.encode(name, "UTF-8")
        val encUserId = URLEncoder.encode(fullUserId, "UTF-8")
        return "${SHOP_BASE_URL}?name=$encName&userId=$encUserId"
    }
}

class SessionManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // --- In-memory current session - ViewModel ku ---
    private val _profileFlow = MutableStateFlow<GemixProfile?>(null)
    val profileFlow: StateFlow<GemixProfile?> = _profileFlow.asStateFlow()

    val currentProfile: GemixProfile?
        get() = _profileFlow.value

    val isLoggedIn: Boolean
        get() = _profileFlow.value != null && _profileFlow.value?.gemixNum?.matches(Regex("\\d{5}")) == true

    init {
        // App open aana odane saved session ah load pannu
        // JS DOMContentLoaded: if (savedSession) { myProfile = JSON.parse(savedSession); startCloudListeners(); }
        _profileFlow.value = getSavedSession()
    }

    // ============================================================
    // VIP SESSION - gemix_vip_session
    // JS: localStorage.setItem("gemix_vip_session", JSON.stringify(myProfile))
    // JS completeUserLogin + gemixRestoreWithMasterKey la ithu thaan
    // ============================================================

    fun saveSession(profile: GemixProfile) {
        val json = JSONObject().apply {
            put("name", profile.name)
            put("gemixNum", profile.gemixNum)
            put("userId", profile.userId)
            put("masterKey", profile.masterKey)
            put("avatarUrl", profile.avatarUrl)
        }.toString()
        prefs.edit().putString(KEY_VIP_SESSION, json).apply()
        _profileFlow.value = profile
    }

    fun getSavedSession(): GemixProfile? {
        val raw = prefs.getString(KEY_VIP_SESSION, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            GemixProfile(
                name = obj.optString("name", ""),
                gemixNum = obj.optString("gemixNum", ""),
                userId = obj.optString("userId", ""),
                masterKey = obj.optString("masterKey", ""),
                avatarUrl = obj.optString("avatarUrl", "")
            ).takeIf { it.gemixNum.isNotEmpty() && it.userId.isNotEmpty() }
        } catch (e: Exception) {
            null
        }
    }

    // JS: monitorActiveSessionLicense - status=="inactive" na
    // localStorage.removeItem("gemix_vip_session") + logout
    fun clearSession() {
        prefs.edit().remove(KEY_VIP_SESSION).apply()
        _profileFlow.value = null
    }

    // ============================================================
    // PENDING LOGIN - gemix_pending_login
    // JS goToGemixShop:
    // localStorage.setItem("gemix_pending_login", JSON.stringify({ name, userId, masterKey, avatarUrl }))
    // Shop ku pogum pothu save pannu, thirumbi vantha pothu restore pannu
    // ============================================================

    fun savePendingLogin(pending: PendingLogin) {
        val json = JSONObject().apply {
            put("name", pending.name)
            put("userId", pending.userId)
            put("masterKey", pending.masterKey)
            put("avatarUrl", pending.avatarUrl)
        }.toString()
        prefs.edit().putString(KEY_PENDING_LOGIN, json).apply()
    }

    fun getPendingLogin(): PendingLogin? {
        val raw = prefs.getString(KEY_PENDING_LOGIN, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            PendingLogin(
                name = obj.optString("name", ""),
                userId = obj.optString("userId", ""),
                masterKey = obj.optString("masterKey", ""),
                avatarUrl = obj.optString("avatarUrl", "")
            )
        } catch (e: Exception) {
            null
        }
    }

    // JS completeUserLogin: localStorage.removeItem("gemix_pending_login")
    fun clearPendingLogin() {
        prefs.edit().remove(KEY_PENDING_LOGIN).apply()
    }

    // ============================================================
    // LAST BACKUP - gemix_last_backup
    // JS: localStorage.setItem("gemix_last_backup", new Date().toISOString())
    // ============================================================

    fun saveLastBackupIso(iso: String) {
        prefs.edit().putString(KEY_LAST_BACKUP, iso).apply()
    }

    fun getLastBackupIso(): String? = prefs.getString(KEY_LAST_BACKUP, null)

    fun saveLastBackupMillis(millis: Long) {
        prefs.edit().putLong(KEY_LAST_BACKUP, millis).apply()
    }

    fun getLastBackupMillis(): Long = try {
        prefs.getLong(KEY_LAST_BACKUP, 0L)
    } catch (_: ClassCastException) {
        0L
    }

    // ============================================================
    // CUSTOM RINGTONE - gemix_custom_ringtone
    // JS: localStorage gemix_custom_ringtone + gemix_custom_ringtone_name
    // File 10 ku theva
    // ============================================================

    fun saveCustomRingtone(dataUrl: String, fileName: String) {
        prefs.edit()
            .putString(KEY_CUSTOM_RINGTONE, dataUrl)
            .putString(KEY_CUSTOM_RINGTONE_NAME, fileName)
            .apply()
    }

    fun getCustomRingtone(): String? = prefs.getString(KEY_CUSTOM_RINGTONE, null)
    fun getCustomRingtoneName(): String? = prefs.getString(KEY_CUSTOM_RINGTONE_NAME, null)
    fun clearCustomRingtone() {
        prefs.edit().remove(KEY_CUSTOM_RINGTONE).remove(KEY_CUSTOM_RINGTONE_NAME).apply()
    }

    // ============================================================
    // LOGIN VALIDATION - JS completeUserLogin la irunthu exact
    // ============================================================

    companion object {
        // JS: if (!name || !userIdSuffix || !masterKey) -> "Please fill Name, User ID & Master Key!"
        // JS: if (!/^\d{5}$/.test(gemixNum)) -> "Gemix Number is locked! Tap the cart icon..."
        fun validateLoginInput(name: String, userIdSuffix: String, masterKey: String, gemixNum: String): String? {
            if (name.isBlank() || userIdSuffix.isBlank() || masterKey.isBlank()) {
                return "Please fill Name, User ID & Master Key!"
            }
            if (!gemixNum.matches(Regex("\\d{5}"))) {
                return "Gemix Number is locked! Tap the cart icon to buy & activate your 5-digit number."
            }
            return null
        }

        // JS: if (!name || !suffix || !masterKey) -> "Fill Name, User ID & Master Key first before opening the Shop!"
        fun validateShopInput(name: String, userIdSuffix: String, masterKey: String): String? {
            if (name.isBlank() || userIdSuffix.isBlank() || masterKey.isBlank()) {
                return "Fill Name, User ID & Master Key first before opening the Shop!"
            }
            return null
        }

        fun fullUserId(suffix: String): String = "G_" + suffix.trim()
        fun suffixFromFullUserId(fullUserId: String): String = fullUserId.removePrefix("G_")
    }
}
