// ============================================================
// GEMIX CONNECT - FILE 11B / 11 - LAST FILE
// Path: app/src/main/java/com/gemix/connect/ui/backup/BackupViewModel.kt
// Source: nee anupina NEW app.js - Backup / Restore UI logic
// ============================================================
package com.gemix.connect.ui.backup

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gemix.connect.data.BackupManager
import com.gemix.connect.data.FirestoreRepo
import com.gemix.connect.data.SessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BackupUiState(
    val isBackingUp: Boolean = false,
    val isRestoring: Boolean = false,
    val lastBackupTime: Long = 0L,
    val toast: String? = null,
    val restoreSuccess: Boolean = false
)

class BackupViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val session = SessionManager(ctx)
    private val repo = FirestoreRepo()
    private val _ui = MutableStateFlow(
        BackupUiState(lastBackupTime = ctx.getSharedPreferences("gemix_prefs", Context.MODE_PRIVATE).getLong("gemix_last_backup", 0L))
    )
    val ui: StateFlow<BackupUiState> = _ui.asStateFlow()

    fun clearToast() { _ui.value = _ui.value.copy(toast = null) }

    // Settings / Profile screen la "Backup Now" button
    fun backupNow(masterKey: String) {
        if (masterKey.isEmpty()) {
            _ui.value = _ui.value.copy(toast = "Master Key kudunga Machi!")
            return
        }
        _ui.value = _ui.value.copy(isBackingUp = true)
        viewModelScope.launch {
            val res = BackupManager.backupNow(ctx, repo, session, masterKey)
            res.onSuccess {
                _ui.value = _ui.value.copy(isBackingUp = false, lastBackupTime = System.currentTimeMillis(), toast = "Backup success! ✅")
            }.onFailure {
                _ui.value = _ui.value.copy(isBackingUp = false, toast = it.message ?: "Backup fail!")
            }
        }
    }

    // Login / Restore screen la "Restore" button
    fun restore(masterKey: String) {
        if (masterKey.isEmpty()) {
            _ui.value = _ui.value.copy(toast = "Master Key kudunga Machi!")
            return
        }
        _ui.value = _ui.value.copy(isRestoring = true)
        viewModelScope.launch {
            val res = BackupManager.restoreWithMasterKey(ctx, repo, session, masterKey)
            res.onSuccess {
                _ui.value = _ui.value.copy(isRestoring = false, restoreSuccess = true, toast = "Restore success! Vanakkam ${it.name} 👋")
            }.onFailure {
                _ui.value = _ui.value.copy(isRestoring = false, toast = it.message ?: "Restore fail!")
            }
        }
    }
}
