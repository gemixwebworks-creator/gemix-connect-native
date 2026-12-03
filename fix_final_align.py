from pathlib import Path
import re

# 1. AuthViewModel.kt: align getLicense (License?) and listenLicense callback
avm = Path("app/src/main/java/com/gemix/connect/ui/auth/AuthViewModel.kt")
if avm.exists():
    txt = avm.read_text()
    txt = re.sub(
        r"private fun Any\?\..*?\n\}",
        "",
        txt,
        flags=re.DOTALL
    )
    txt = re.sub(
        r"val snap = repo\.getLicense\(([^)]+)\)\s+if \(snap != null && snap\.exists\(\)\) \{\s+val rawNum = \(snap\.getString\(\"gemixNum\"\) \?: \"\"\)\.trim\(\)\s+val status = \(snap\.getString\(\"status\"\) \?: \"\"\)\.lowercase\(\)",
        r"val lic = repo.getLicense(\1)\n                if (lic != null) {\n                    val rawNum = lic.gemixNum.trim()\n                    val status = lic.status.lowercase()",
        txt
    )
    txt = re.sub(
        r"val snap = repo\.getLicense\(([^)]+)\)\s+if \(snap != null && snap\.exists\(\)\) \{\s+val status = \(snap\.getString\(\"status\"\) \?: \"\"\)\.lowercase\(\)\s+val licensedNum = \(snap\.getString\(\"gemixNum\"\) \?: \"\"\)\.trim\(\)",
        r"val lic = repo.getLicense(\1)\n                if (lic != null) {\n                    val status = lic.status.lowercase()\n                    val licensedNum = lic.gemixNum.trim()",
        txt
    )
    txt = re.sub(
        r"monitorJob = viewModelScope\.launch \{\s+repo\.listenLicense\(([^)]+)\)\.collect \{[^}]*\}\s+\}",
        r'monitorJob?.cancel()\n        repo.listenLicense(\1) { lic ->\n            val status = (lic?.status ?: "").lowercase()\n            if (status == "inactive" || status == "deactivated" || status == "blocked") {\n                logout("Your license was deactivated. Please contact support.")\n            }\n        }',
        txt
    )
    avm.write_text(txt)

# 2. BackupManager.kt: remove duplicate/conflicting Base64 & GemixUser, align GemixProfile & saveSession
bm = Path("app/src/main/java/com/gemix/connect/data/BackupManager.kt")
if bm.exists():
    lines = bm.read_text().splitlines()
    pkg = next((l for l in lines if l.strip().startswith("package ")), "package com.gemix.connect.data")
    body = []
    for l in lines:
        s = l.strip()
        if s.startswith("package ") or s.startswith("import ") or s.startswith("typealias GemixUser"):
            continue
        body.append(l)
    fixed_imports = [
        "import android.content.Context",
        "import android.util.Base64",
        "import com.gemix.connect.data.model.GemixProfile",
        "import java.security.MessageDigest",
    ]
    txt = "\n".join([pkg, ""] + fixed_imports + [""] + body) + "\n"
    txt = txt.replace("Result<GemixUser>", "Result<GemixProfile>")
    txt = txt.replace("val user = GemixUser(", "val user = GemixProfile(")
    txt = re.sub(r",?\s*masterKeyHash\s*=\s*[^\n,)]+", "", txt)
    txt = txt.replace("session.saveSession(user, masterKey)", "session.saveSession(user)")
    txt = txt.replace("repo.saveKeyIndex(sha256Hex(masterKey), profile.userId, profile.gemixNum)", "repo.saveKeyIndex(profile.userId, profile.gemixNum)")
    bm.write_text(txt)

# 3. CallViewModel.kt: fix listenIncomingCall callback and createCallDoc call
cvm = Path("app/src/main/java/com/gemix/connect/ui/call/CallViewModel.kt")
if cvm.exists():
    txt = cvm.read_text()
    txt = re.sub(
        r"incomingJob = viewModelScope\.launch \{\s+repo\.listenIncomingCall\(([^)]+)\)\.collect \{[\s\S]*?\n\s*\}\s*\}",
        r'''repo.listenIncomingCall(\1) { data ->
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
            }''',
        txt
    )
    txt = re.sub(
        r"repo\.createCallDoc\([\s\S]*?\n\s*\)",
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
    cvm.write_text(txt)

# 4. ChatViewModel.kt: ensure imports stay at top right after package
chat = Path("app/src/main/java/com/gemix/connect/ui/chat/ChatViewModel.kt")
if chat.exists():
    lines = chat.read_text().splitlines()
    pkg = next((l for l in lines if l.strip().startswith("package ")), "package com.gemix.connect.ui.chat")
    imports, rest = [], []
    for l in lines:
        s = l.strip()
        if s.startswith("package "):
            continue
        elif s.startswith("import "):
            if s not in imports:
                imports.append(s)
        else:
            rest.append(l)
    chat.write_text("\n".join([pkg, ""] + imports + [""] + rest) + "\n")

# 5. Notification.kt: ensure any reassigned local val is var
notif = Path("app/src/main/java/com/gemix/connect/ui/notification/Notification.kt")
if notif.exists():
    ntxt = notif.read_text()
    for name in ["callerName", "peerNum", "isVideo", "label", "openIntent", "notif"]:
        if len(re.findall(rf"\b{name}\s*=", ntxt)) > 1:
            ntxt = re.sub(rf"\bval\s+{name}\b", f"var {name}", ntxt, count=1)
    notif.write_text(ntxt)

print("Final alignment applied.")
