// ============================================================
// GEMIX CONNECT - NATIVE RESTART - FILE 4 / 11
// Path: app/src/main/java/com/gemix/connect/data/model/Models.kt
// Source: nee anupina NEW app.js - exact field names
// ============================================================
// Ithu mattum paste pannu. File 1,2,3 ah thodathe.
// Adutha file: data/FirestoreRepo.kt (licenses/users/chats)
// ============================================================
// MUKKIYAM: Firestore field names ah maatha koodathu.
// Web la enna name iruko, athe thaan Native la.
// Maathina pazhaya data sync aagathu.
// ============================================================
package com.gemix.connect.data.model

import com.gemix.connect.ui.theme.GemixColors
import androidx.compose.ui.graphics.Color

// --- Profile ---
// JS: myProfile = { name, gemixNum, userId, masterKey, avatarUrl }
// Firestore: users/{gemixNum} + local: gemix_vip_session
data class GemixProfile(
    val name: String = "",
    val gemixNum: String = "", // 5 digits, e.g. "12345"
    val userId: String = "", // G_ + suffix, e.g. "G_abc"
    val masterKey: String = "",
    val avatarUrl: String = ""
) {
    // G_ prefix illa na kooda safe ah handle pannum
    val userIdSuffix: String
        get() = userId.removePrefix("G_")

    val initial: String
        get() = name.firstOrNull()?.uppercase() ?: "?"
}

// --- Pending Login (Shop ku pogum pothu save pannuvom) ---
// JS: localStorage gemix_pending_login = { name, userId, masterKey, avatarUrl }
// Shop URL: gemix-shop.web.app/?name=..&userId=..
data class PendingLogin(
    val name: String = "",
    val userId: String = "",
    val masterKey: String = "",
    val avatarUrl: String = ""
)

// --- License ---
// Firestore: licenses/{fullUserId} = { gemixNum, status }
// status = "active" / "inactive"
// JS: applyLicenseSnapshotToInput - status=="active" + 5 digits na mattum auto-fill
data class License(
    val gemixNum: String = "",
    val status: String = "" // "active" / "inactive"
) {
    val isActive: Boolean
        get() = status.lowercase() == "active" && gemixNum.matches(Regex("\\d{5}"))
}

// --- Contact ---
// JS: newContact = { name, gemixId, note, avatarUrl, initial }
// Firestore: users/{myGemixNum}/contacts/{gemixId}
data class GemixContact(
    val name: String = "",
    val gemixId: String = "", // 5 digits - peer oda Gemix Number
    val note: String = "",
    val avatarUrl: String = "",
    val initial: String = ""
) {
    // activeChatPeer ku theva
    // JS: activeChatPeer = { name, gemixId, initial, note, avatarUrl }
    fun toActivePeer(): ActiveChatPeer = ActiveChatPeer(
        name = name,
        gemixId = gemixId,
        initial = initial.ifEmpty { name.firstOrNull()?.uppercase() ?: "?" },
        note = note,
        avatarUrl = avatarUrl
    )
}

// --- Active Chat Peer ---
// JS: window.activeChatPeer
data class ActiveChatPeer(
    val name: String = "",
    val gemixId: String = "",
    val initial: String = "",
    val note: String = "",
    val avatarUrl: String = ""
)

// --- Message Type ---
// JS: type = "text" / "image" / "video" / "audio" / file (pdf/doc)
enum class MessageType(val value: String) {
    TEXT("text"),
    IMAGE("image"),
    VIDEO("video"),
    AUDIO("audio"),
    FILE("file");

    companion object {
        fun from(value: String?): MessageType {
            return when (value?.lowercase()) {
                "image" -> IMAGE
                "video" -> VIDEO
                "audio" -> AUDIO
                "file", "pdf", "doc", "document" -> FILE
                else -> TEXT
            }
        }
    }
}

// --- Tick Status ---
// JS: TICK_RANK = { sent: 1, delivered: 2, read: 3 }
// JS: TICK_GLYPH = { sent: "✓", delivered: "✓✓", read: "✓✓" }
// JS: normalizeStatus - "read"/"seen"/"blue" -> read, "delivered"/"double" -> delivered
// Firestore: messages/{id} = { status, delivered }
// NATIVE RULE (nee sonna maari):
// Single = Red, Double = Orange, Read = Green
// Web CSS la read = #38bdf8 Blue irunthuchu - Native la Green thaan.
enum class TickStatus(
    val rank: Int,
    val glyph: String,
    val firestoreValue: String
) {
    SENT(1, "✓", "sent"),
    DELIVERED(2, "✓✓", "delivered"),
    READ(3, "✓✓", "read");

    // Theme.kt la irunthu colour edukkurom
    val color: Color
        get() = when (this) {
            SENT -> GemixColors.TickSent // #FF4B5C Red
            DELIVERED -> GemixColors.TickDelivered // #FF8C00 Orange
            READ -> GemixColors.TickRead // #2ECC71 Green
        }

    companion object {
        fun fromFirestore(status: String?, delivered: Boolean = false): TickStatus {
            return when (status?.lowercase()) {
                "read", "seen", "blue" -> READ
                "delivered", "double" -> DELIVERED
                "sent" -> SENT
                else -> if (delivered) DELIVERED else SENT
            }
        }

        // Rank check - Web la maari thaan: rank kuraiya koodathu
        // e.g. read -> delivered ku pogakoodathu
        fun canUpgrade(from: TickStatus, to: TickStatus): Boolean {
            return to.rank >= from.rank
        }
    }
}

// --- Chat Message ---
// Firestore: chats/{chatId}/messages/{msgId}
// chatId = [myGemixNum, peerGemixNum].sort().join("_") - JS sendMessage la ipdi thaan
// JS sendMessage (text):
// { senderGemixNum, senderName, type:"text", text, status, delivered, createdAt }
// JS voice: { senderGemixNum, senderName, type:"audio", fileUrl, duration, status, delivered, createdAt }
// JS media: { senderGemixNum, senderName, type, fileUrl, fileName, caption, status, delivered, createdAt }
// JS forward: + forwarded = true
data class ChatMessage(
    val id: String = "",
    val chatId: String = "",
    val senderGemixNum: String = "",
    val senderName: String = "",
    val type: MessageType = MessageType.TEXT,
    val text: String = "",
    val caption: String = "",
    val fileUrl: String = "",
    val fileName: String = "",
    val duration: String = "0:00", // voice note ku mattum
    val forwarded: Boolean = false,
    val status: String = "sent", // Firestore raw: "sent"/"delivered"/"read"
    val delivered: Boolean = false,
    val createdAtMillis: Long = 0L
) {
    // Tick - Firestore status la irunthu canonical ah compute pannurom
    // JS: gemixComputeCanonicalTick(msg) - athe logic thaan
    val tick: TickStatus
        get() = TickStatus.fromFirestore(status, delivered)

    // Naan anupina message ah? Tick kaatanum na ithu true ah irukanum
    fun isSentBy(myGemixNum: String): Boolean = senderGemixNum == myGemixNum

    // Long-press modal la copy kaatanum ah?
    // JS: copyBtn visible if (msg.text || msg.caption)
    val canCopy: Boolean
        get() = text.isNotEmpty() || caption.isNotEmpty()

    // Long-press modal la download kaatanum ah?
    // JS: downloadBtn visible if msg.fileUrl
    val canDownload: Boolean
        get() = fileUrl.isNotEmpty()

    companion object {
        // chatId rule - Web ku 100% match aaganum
        fun buildChatId(a: String, b: String): String {
            return listOf(a, b).sorted().joinToString("_")
        }
    }
}

// --- Call / Presence (File 8-9 ku theva, ippo model mattum) ---
// Firestore: users/{gemixNum} = { online, lastSeen, ... }
// JS: gemixSetMyPresence / gemixCheckPeerOnline / gemixEvaluatePeerActive
data class PeerPresence(
    val gemixNum: String = "",
    val online: Boolean = false,
    val lastSeenMillis: Long = 0L
)
