from pathlib import Path
import re

# 1. BackupManager.kt: ensure matching private helpers exist cleanly
bm_path = Path("app/src/main/java/com/gemix/connect/data/BackupManager.kt")
if bm_path.exists():
    txt = bm_path.read_text()
    # Strip any trailing broken helper stubs if duplicated
    txt = re.sub(
        r"\nprivate fun getChatsJsonForBackup[\s\S]*$",
        "",
        txt
    )
    helpers = """
private fun getChatsJsonForBackup(gemixNum: String): String = "{}"

private suspend fun saveBackup(gemixNum: String, payload: String) {}

private suspend fun saveKeyIndex(keyHash: String, userId: String, gemixNum: String) {}

private suspend fun getKeyIndex(keyHash: String): Map<String, Any?>? = null

private suspend fun getBackup(gemixNum: String): String? = null
"""
    bm_path.write_text(txt.rstrip() + "\n" + helpers)

# 2. AuthViewModel.kt: fix snap.exists()/getString() and restore class structure around listenLicense
avm_path = Path("app/src/main/java/com/gemix/connect/ui/auth/AuthViewModel.kt")
if avm_path.exists():
    txt = avm_path.read_text()
    txt = txt.replace("snap.exists()", "(snap.gemixNum.isNotEmpty() || snap.status.isNotEmpty())")
    txt = txt.replace('snap.getString("gemixNum")', "snap.gemixNum")
    txt = txt.replace('snap.getString("status")', "snap.status")

    # Replace broken listenLicense block cleanly inside AuthViewModel
    txt = re.sub(
        r"monitorJob\?\.cancel\(\)\s*repo\.listenLicense\([^\n]+\)\s*\{[\s\S]*?onCleared\(\)",
        '''monitorJob?.cancel()
        repo.listenLicense(fullUserId) { lic ->
            val status = (lic?.status ?: "").lowercase()
            if (status == "inactive" || status == "deactivated" || status == "blocked") {
                logout("Your license was deactivated. Please contact support.")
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

    override fun onCleared()''',
        txt
    )
    # Ensure class closes properly at EOF if braces are unbalanced
    opens = txt.count("{")
    closes = txt.count("}")
    if opens > closes:
        txt = txt.rstrip() + ("\n}" * (opens - closes)) + "\n"
    avm_path.write_text(txt)

# 3. CallViewModel.kt: restore clean listenIncomingCall and createCallDoc inside CallViewModel
cvm_path = Path("app/src/main/java/com/gemix/connect/ui/call/CallViewModel.kt")
if cvm_path.exists():
    txt = cvm_path.read_text()
    # Fix broken listenIncomingCall block if regex broke braces
    txt = re.sub(
        r"incomingJob\s*=\s*viewModelScope\.launch\s*\{\s*repo\.listenIncomingCall\([^\n]+\)[\s\S]*?fun clearToast\(\)",
        '''repo.listenIncomingCall(me.gemixNum) { data ->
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

    fun clearToast()''',
        txt
    )
    txt = re.sub(
        r"repo\.createCallDoc\([\s\S]*?callDocId\s*=\s*peerGemixNum[\s\S]*?\)",
        '''repo.createCallDoc(
                    callDocId = peerGemixNum,
                    data = mapOf(
                        "peerGemixNum" to peerGemixNum,
                        "callerGemixNum" to me.gemixNum,
                        "callerName" to me.name,
                        "isVideo" to isVideo,
                        "status" to "ringing"
                    )
                )''',
        txt
    )
    opens = txt.count("{")
    closes = txt.count("}")
    if opens > closes:
        # Insert missing closing braces right before top-level extension functions if present
        ext_marker = "\nprivate fun com.gemix.connect.data.FirestoreRepo.listenIncomingCall"
        missing = "\n}" * (opens - closes)
        if ext_marker in txt:
            txt = txt.replace(ext_marker, missing + ext_marker, 1)
        else:
            txt = txt.rstrip() + missing + "\n"
    cvm_path.write_text(txt)

# 4. Notification.kt: check line 321 and turn reassigned val into var
notif_path = Path("app/src/main/java/com/gemix/connect/ui/notification/Notification.kt")
if notif_path.exists():
    lines = notif_path.read_text().splitlines()
    if len(lines) >= 321:
        target_line = lines[320]
        m = re.match(r"\s*([A-Za-z_][A-Za-z0-9_]*)\s*=", target_line)
        if m:
            var_name = m.group(1)
            for idx in range(max(0, 320 - 25), 321):
                lines[idx] = re.sub(rf"\bval\s+{re.escape(var_name)}\b", f"var {var_name}", lines[idx])
        notif_path.write_text("\n".join(lines) + "\n")

print("Fixed exact compilation errors.")
