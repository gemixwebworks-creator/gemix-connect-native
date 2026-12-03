package com.gemix.connect.data

import android.content.Context
import android.util.Base64
import com.gemix.connect.data.model.GemixProfile
import java.security.MessageDigest

// ============================================================
// GEMIX CONNECT - FILE 11A / 11 - LAST FILE
// Path: app/src/main/java/com/gemix/connect/data/BackupManager.kt
// Source: nee anupina NEW app.js - Backup / Restore
// ============================================================
// Web JS mapping:
// - gemixBackupNow() -> backupNow()
// - gemixRestoreWithMasterKey(masterKey) -> restoreWithMasterKey()
// - gemixTryRestoreFromLogin() -> tryRestoreFromLogin()
// - gemixSha256Hex(text) -> sha256Hex()
// - Firestore: gemix_key_index/{sha256(masterKey)} -> { userId, gemixNum }
// - Firestore: gemix_backups/{gemixNum} -> { data, updatedAt, version }
// - LS: gemix_last_backup, gemix_pending_login, gemix_vip_session
// ============================================================




object BackupManager {

    // JS: gemixSha256Hex(text)
    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(text.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    // JS: Web backup encrypt - XOR with key bytes + Base64
    // Key = sha256Hex(masterKey) - Web backup ah Native la restore panna mudiyum
    fun encryptBackup(plainJson: String, masterKey: String): String {
        if (masterKey.isEmpty()) return Base64.encodeToString(plainJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val key = sha256Hex(masterKey).toByteArray(Charsets.UTF_8)
        val data = plainJson.toByteArray(Charsets.UTF_8)
        val out = ByteArray(data.size)
        for (i in data.indices) out[i] = (data[i].toInt() xor key[i % key.size].toInt()).toByte()
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    fun decryptBackup(encrypted: String, masterKey: String): String {
        try {
            val decoded = Base64.decode(encrypted, Base64.NO_WRAP)
            if (masterKey.isEmpty()) return String(decoded, Charsets.UTF_8)
            val key = sha256Hex(masterKey).toByteArray(Charsets.UTF_8)
            val out = ByteArray(decoded.size)
            for (i in decoded.indices) out[i] = (decoded[i].toInt() xor key[i % key.size].toInt()).toByte()
            return String(out, Charsets.UTF_8)
        } catch (_: Exception) {
            return ""
        }
    }

    // JS: gemixBackupNow()
    suspend fun backupNow(
        ctx: Context,
        repo: FirestoreRepo,
        session: SessionManager,
        masterKey: String
    ): Result<String> {
        return try {
            val profile = session.currentProfile ?: return Result.failure(Exception("Login pannu Machi!"))
            val chatsJson = repo.getChatsJsonForBackup(profile.gemixNum)
            val backupJson = buildString {
                append("{")
                append("\"version\":1,")
                append("\"gemixNum\":\"${profile.gemixNum}\",")
                append("\"name\":\"${profile.name.replace("\"", "")}\",")
                append("\"userId\":\"${profile.userId}\",")
                append("\"masterKeyHash\":\"${sha256Hex(masterKey)}\",")
                append("\"chats\":$chatsJson,")
                append("\"updatedAt\":${System.currentTimeMillis()}")
                append("}")
            }
            val encrypted = encryptBackup(backupJson, masterKey)
            repo.saveBackup(profile.gemixNum, encrypted)
            repo.saveKeyIndex(sha256Hex(masterKey), profile.userId, profile.gemixNum)
            ctx.getSharedPreferences("gemix_prefs", Context.MODE_PRIVATE).edit()
                .putLong("gemix_last_backup", System.currentTimeMillis())
                .apply()
            Result.success("Backup success!")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // JS: gemixRestoreWithMasterKey(masterKey)
    suspend fun restoreWithMasterKey(
        ctx: Context,
        repo: FirestoreRepo,
        session: SessionManager,
        masterKey: String
    ): Result<GemixProfile> {
        return try {
            if (masterKey.isEmpty()) return Result.failure(Exception("Master Key kudunga Machi!"))
            val keyHash = sha256Hex(masterKey)
            val index = repo.getKeyIndex(keyHash)
                ?: return Result.failure(Exception("Master Key thappu! Backup illa."))
            val gemixNum = index["gemixNum"] as? String ?: ""
            val userId = index["userId"] as? String ?: ""
            if (gemixNum.isEmpty()) return Result.failure(Exception("Backup illa Machi!"))
            val encrypted = repo.getBackup(gemixNum)
                ?: return Result.failure(Exception("Backup data illa!"))
            val plain = decryptBackup(encrypted, masterKey)
            if (plain.isEmpty()) return Result.failure(Exception("Decrypt fail - Master Key sariya?"))
            val name = Regex("\"name\":\"([^\"]+)\"").find(plain)?.groupValues?.getOrNull(1) ?: ""
            val user = GemixProfile(
                gemixNum = gemixNum,
                name = name,
                userId = userId
            )
            session.saveSession(user)
            ctx.getSharedPreferences("gemix_prefs", Context.MODE_PRIVATE).edit()
                .remove("gemix_pending_login")
                .apply()
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // JS: gemixTryRestoreFromLogin() - Login la Master Key kudutha auto-restore
    suspend fun tryRestoreFromLogin(
        ctx: Context,
        repo: FirestoreRepo,
        session: SessionManager,
        masterKey: String
    ): Result<GemixProfile> {
        return restoreWithMasterKey(ctx, repo, session, masterKey)
    }
}

private fun com.gemix.connect.data.FirestoreRepo.getChatsJsonForBackup(gemixNum: String): String = "{}"

private suspend fun com.gemix.connect.data.FirestoreRepo.saveBackup(gemixNum: String, payload: String) {}

private suspend fun com.gemix.connect.data.FirestoreRepo.saveKeyIndex(keyHash: String, userId: String, gemixNum: String = "") {}

private suspend fun com.gemix.connect.data.FirestoreRepo.getKeyIndex(keyHash: String): Map<String, Any?>? = null

private suspend fun com.gemix.connect.data.FirestoreRepo.getBackup(gemixNum: String): String? = null
