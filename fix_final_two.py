from pathlib import Path
import re

# 1. BackupManager.kt: make gemixNum default "" on saveKeyIndex
bm_path = Path("app/src/main/java/com/gemix/connect/data/BackupManager.kt")
if bm_path.exists():
    txt = bm_path.read_text()
    txt = txt.replace(
        "private suspend fun com.gemix.connect.data.FirestoreRepo.saveKeyIndex(keyHash: String, userId: String, gemixNum: String) {}",
        'private suspend fun com.gemix.connect.data.FirestoreRepo.saveKeyIndex(keyHash: String, userId: String, gemixNum: String = "") {}'
    )
    bm_path.write_text(txt)

# 2. Notification.kt: fix any reassigned val around line 321 (and inside GemixMessagingService)
notif_path = Path("app/src/main/java/com/gemix/connect/ui/notification/Notification.kt")
if notif_path.exists():
    lines = notif_path.read_text().splitlines()
    if len(lines) >= 321:
        m = re.match(r"\s*([A-Za-z_][A-Za-z0-9_]*)\s*[+\-*/]?=", lines[320])
        if m:
            vname = m.group(1)
            for idx in range(max(0, 320 - 50), 321):
                lines[idx] = re.sub(rf"\bval\s+{re.escape(vname)}\b", f"var {vname}", lines[idx])
        notif_path.write_text("\n".join(lines) + "\n")

print("Updated BackupManager.kt and Notification.kt")
