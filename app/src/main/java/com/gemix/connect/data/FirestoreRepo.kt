// ============================================================
// GEMIX CONNECT - NATIVE RESTART - FILE 5 / 11
// Path: app/src/main/java/com/gemix/connect/data/FirestoreRepo.kt
// Source: nee anupina NEW app.js - exact Firestore paths / fields
// ============================================================
// Ithu mattum paste pannu. File 1-4 ah thodathe.
// Adutha file: data/SessionManager.kt (gemix_vip_session + gemix_pending_login)
// ============================================================
// MUKKIYAM: Firestore path / field names ah maatha koodathu.
// Web la enna iruko, athe thaan Native la.
// Maathina pazhaya data sync aagathu.
// ============================================================
// build.gradle (Module: app) la ithu irukanum:
// implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
// implementation("com.google.firebase:firebase-firestore-ktx")
// Illa na ithu build aagathu - File 5 ku munnadi check pannidu.
// ============================================================
package com.gemix.connect.data

import com.gemix.connect.data.model.ActiveChatPeer
import com.gemix.connect.data.model.ChatMessage
import com.gemix.connect.data.model.GemixContact
import com.gemix.connect.data.model.GemixProfile
import com.gemix.connect.data.model.License
import com.gemix.connect.data.model.MessageType
import com.gemix.connect.data.model.PeerPresence
import com.gemix.connect.data.model.TickStatus
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

// --- Firestore collection / doc names - Web app.js la irunthu exact ---
// JS: doc(db, "licenses", fullUserId)
// JS: doc(db, "users", gemixNum)
// JS: collection(db, "users", myGemixNum, "contacts")
// JS: collection(db, "chats", chatId, "messages")
// JS: doc(db, "calls", callDocId)
object FirestorePaths {
    const val LICENSES = "licenses"
    const val USERS = "users"
    const val CONTACTS = "contacts"
    const val CHATS = "chats"
    const val MESSAGES = "messages"
    const val CALLS = "calls"
}

class FirestoreRepo(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    // ============================================================
    // LICENSE - Shop auto-fill + Active session monitor
    // JS: watchLicenseAutoFill() + monitorActiveSessionLicense()
    // Firestore: licenses/{G_xxx} = { gemixNum, status }
    // ============================================================

    // One-time fetch - Shop la irunthu thirumbi vantha pothu
    // JS: getDoc(doc(db, "licenses", fullUserId)) -> applyLicenseSnapshotToInput
    suspend fun getLicense(fullUserId: String): License? {
        return try {
            val snap = db.collection(FirestorePaths.LICENSES)
                .document(fullUserId)
                .get()
                .await()
            if (!snap.exists()) return null
            License(
                gemixNum = snap.getString("gemixNum") ?: "",
                status = snap.getString("status") ?: ""
            )
        } catch (e: Exception) {
            null
        }
    }

    // Live listener - Login screen la suffix type panna pothu auto-fill
    // JS: onSnapshot(doc(db, "licenses", fullUserId), applyLicenseSnapshotToInput)
    fun listenLicense(fullUserId: String, onLicense: (License?) -> Unit): ListenerRegistration {
        return db.collection(FirestorePaths.LICENSES)
            .document(fullUserId)
            .addSnapshotListener { snap, _ ->
                if (snap == null || !snap.exists()) {
                    onLicense(null)
                    return@addSnapshotListener
                }
                onLicense(
                    License(
                        gemixNum = snap.getString("gemixNum") ?: "",
                        status = snap.getString("status") ?: ""
                    )
                )
            }
    }

    // Live monitor - Login aana aprom license "inactive" aana logout
    // JS: monitorActiveSessionLicense(userId) - status=="inactive" na
    // localStorage.removeItem("gemix_vip_session") + alert
    fun listenActiveSessionLicense(
        fullUserId: String,
        onInactive: () -> Unit
    ): ListenerRegistration {
        return db.collection(FirestorePaths.LICENSES)
            .document(fullUserId)
            .addSnapshotListener { snap, _ ->
                if (snap == null || !snap.exists()) return@addSnapshotListener
                val status = (snap.getString("status") ?: "").lowercase()
                if (status == "inactive") onInactive()
            }
    }

    // ============================================================
    // USERS / PROFILE / PRESENCE
    // JS: setDoc(doc(db, "users", gemixNum), {...}, { merge: true })
    // JS: gemixSetMyPresence - { online, isOnline, lastSeen, inGemixApp }
    // ============================================================

    suspend fun saveUserProfile(profile: GemixProfile) {
        try {
            db.collection(FirestorePaths.USERS)
                .document(profile.gemixNum)
                .set(
                    mapOf(
                        "name" to profile.name,
                        "gemixNum" to profile.gemixNum,
                        "userId" to profile.userId,
                        "avatarUrl" to profile.avatarUrl
                    ),
                    SetOptions.merge()
                )
                .await()
        } catch (e: Exception) { }
    }

    // JS: extractPeerAvatar - avatarUrl || photoURL || avatar || profilePic
    suspend fun getPeerAvatar(gemixNum: String): String {
        return try {
            val snap = db.collection(FirestorePaths.USERS)
                .document(gemixNum)
                .get()
                .await()
            if (!snap.exists()) return ""
            snap.getString("avatarUrl")
                ?: snap.getString("photoURL")
                ?: snap.getString("avatar")
                ?: snap.getString("profilePic")
                ?: ""
        } catch (e: Exception) { "" }
    }

    suspend fun setMyPresence(gemixNum: String, isOnline: Boolean) {
        if (gemixNum.isEmpty()) return
        try {
            db.collection(FirestorePaths.USERS)
                .document(gemixNum)
                .set(
                    mapOf(
                        "online" to isOnline,
                        "isOnline" to isOnline,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "inGemixApp" to isOnline
                    ),
                    SetOptions.merge()
                )
                .await()
        } catch (e: Exception) { }
    }

    // Peer online ah? - JS: gemixCheckPeerOnline / gemixEvaluatePeerActive
    fun listenPeerPresence(gemixNum: String, onPresence: (PeerPresence) -> Unit): ListenerRegistration {
        return db.collection(FirestorePaths.USERS)
            .document(gemixNum)
            .addSnapshotListener { snap, _ ->
                if (snap == null || !snap.exists()) {
                    onPresence(PeerPresence(gemixNum = gemixNum, online = false))
                    return@addSnapshotListener
                }
                val online = snap.getBoolean("online") == true || snap.getBoolean("isOnline") == true
                onPresence(PeerPresence(gemixNum = gemixNum, online = online))
            }
    }

    // ============================================================
    // CONTACTS
    // JS: setDoc(doc(db, "users", myGemixNum, "contacts", gemixId), newContact)
    // newContact = { name, gemixId, note, avatarUrl, initial, createdAt }
    // ============================================================

    suspend fun saveContact(myGemixNum: String, contact: GemixContact) {
        try {
            db.collection(FirestorePaths.USERS)
                .document(myGemixNum)
                .collection(FirestorePaths.CONTACTS)
                .document(contact.gemixId)
                .set(
                    mapOf(
                        "name" to contact.name,
                        "gemixId" to contact.gemixId,
                        "note" to contact.note,
                        "avatarUrl" to contact.avatarUrl,
                        "initial" to contact.initial,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        } catch (e: Exception) { }
    }

    // Contacts list live - Chat screen ku
    fun listenContacts(myGemixNum: String, onContacts: (List<GemixContact>) -> Unit): ListenerRegistration {
        return db.collection(FirestorePaths.USERS)
            .document(myGemixNum)
            .collection(FirestorePaths.CONTACTS)
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val list = snap.documents.map { d ->
                    GemixContact(
                        name = d.getString("name") ?: "",
                        gemixId = d.getString("gemixId") ?: d.id,
                        note = d.getString("note") ?: "",
                        avatarUrl = d.getString("avatarUrl") ?: "",
                        initial = d.getString("initial") ?: ""
                    )
                }
                onContacts(list)
            }
    }

    // ============================================================
    // CHAT MESSAGES
    // JS: chatId = [myGemixNum, peerGemixId].sort().join("_")
    // JS: collection(db, "chats", chatId, "messages")
    // ============================================================

    fun listenMessages(
        myGemixNum: String,
        peerGemixNum: String,
        onMessages: (List<ChatMessage>) -> Unit
    ): ListenerRegistration {
        val chatId = ChatMessage.buildChatId(myGemixNum, peerGemixNum)
        return db.collection(FirestorePaths.CHATS)
            .document(chatId)
            .collection(FirestorePaths.MESSAGES)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val list = snap.documents.map { d -> d.toChatMessage(chatId) }
                onMessages(list)
            }
    }

    // JS: sendMessage - text
    // { senderGemixNum, senderName, type:"text", text, status, delivered, createdAt }
    suspend fun sendTextMessage(
        myProfile: GemixProfile,
        peer: ActiveChatPeer,
        text: String,
        initialTick: TickStatus
    ): String? {
        return try {
            val chatId = ChatMessage.buildChatId(myProfile.gemixNum, peer.gemixId)
            val ref = db.collection(FirestorePaths.CHATS)
                .document(chatId)
                .collection(FirestorePaths.MESSAGES)
                .add(
                    mapOf(
                        "senderGemixNum" to myProfile.gemixNum,
                        "senderName" to myProfile.name,
                        "type" to "text",
                        "text" to text,
                        "status" to initialTick.firestoreValue,
                        "delivered" to (initialTick != TickStatus.SENT),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            ref.id
        } catch (e: Exception) { null }
    }

    // JS: media send - { senderGemixNum, senderName, type, fileUrl, fileName, caption, status, delivered, createdAt }
    suspend fun sendMediaMessage(
        myProfile: GemixProfile,
        peer: ActiveChatPeer,
        type: MessageType,
        fileUrl: String,
        fileName: String,
        caption: String,
        initialTick: TickStatus
    ): String? {
        return try {
            val chatId = ChatMessage.buildChatId(myProfile.gemixNum, peer.gemixId)
            val ref = db.collection(FirestorePaths.CHATS)
                .document(chatId)
                .collection(FirestorePaths.MESSAGES)
                .add(
                    mapOf(
                        "senderGemixNum" to myProfile.gemixNum,
                        "senderName" to myProfile.name,
                        "type" to type.value,
                        "fileUrl" to fileUrl,
                        "fileName" to fileName,
                        "caption" to caption,
                        "status" to initialTick.firestoreValue,
                        "delivered" to (initialTick != TickStatus.SENT),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            ref.id
        } catch (e: Exception) { null }
    }

    // JS: voice note - { senderGemixNum, senderName, type:"audio", fileUrl, duration, status, delivered, createdAt }
    suspend fun sendVoiceMessage(
        myProfile: GemixProfile,
        peer: ActiveChatPeer,
        fileUrl: String,
        duration: String,
        initialTick: TickStatus
    ): String? {
        return try {
            val chatId = ChatMessage.buildChatId(myProfile.gemixNum, peer.gemixId)
            val ref = db.collection(FirestorePaths.CHATS)
                .document(chatId)
                .collection(FirestorePaths.MESSAGES)
                .add(
                    mapOf(
                        "senderGemixNum" to myProfile.gemixNum,
                        "senderName" to myProfile.name,
                        "type" to "audio",
                        "fileUrl" to fileUrl,
                        "duration" to duration,
                        "status" to initialTick.firestoreValue,
                        "delivered" to (initialTick != TickStatus.SENT),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            ref.id
        } catch (e: Exception) { null }
    }

    // JS: forward - payload la forwarded = true + original fields
    suspend fun forwardMessage(
        myProfile: GemixProfile,
        targetPeerGemixId: String,
        original: ChatMessage
    ): String? {
        return try {
            val chatId = ChatMessage.buildChatId(myProfile.gemixNum, targetPeerGemixId)
            val ref = db.collection(FirestorePaths.CHATS)
                .document(chatId)
                .collection(FirestorePaths.MESSAGES)
                .add(
                    mapOf(
                        "senderGemixNum" to myProfile.gemixNum,
                        "senderName" to myProfile.name,
                        "type" to original.type.value,
                        "text" to original.text,
                        "caption" to original.caption,
                        "fileUrl" to original.fileUrl,
                        "fileName" to original.fileName,
                        "duration" to original.duration,
                        "forwarded" to true,
                        "status" to "sent",
                        "delivered" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            ref.id
        } catch (e: Exception) { null }
    }

    // ============================================================
    // TICK UPDATES - Rank kuraiya koodathu
    // JS: gemixComputeCanonicalTick + updateDoc - peer active na delivered,
    //     receiver open panna read
    // ============================================================

    // Peer active ah iruntha - en message ah delivered aakku
    // JS: updateDoc(doc(db, "chats", chatId, "messages", id), { status:"delivered", delivered:true })
    suspend fun markDelivered(chatId: String, messageId: String) {
        try {
            db.collection(FirestorePaths.CHATS)
                .document(chatId)
                .collection(FirestorePaths.MESSAGES)
                .document(messageId)
                .update(
                    mapOf(
                        "status" to "delivered",
                        "delivered" to true
                    )
                )
                .await()
        } catch (e: Exception) { }
    }

    // Receiver chat open panna - message ah read aakku
    // JS: updateDoc(..., { status:"read", delivered:true, readAt: serverTimestamp() })
    suspend fun markRead(chatId: String, messageId: String) {
        try {
            db.collection(FirestorePaths.CHATS)
                .document(chatId)
                .collection(FirestorePaths.MESSAGES)
                .document(messageId)
                .update(
                    mapOf(
                        "status" to "read",
                        "delivered" to true,
                        "readAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        } catch (e: Exception) { }
    }

    // JS: deleteSelectedMessage - deleteDoc
    suspend fun deleteMessage(chatId: String, messageId: String) {
        try {
            db.collection(FirestorePaths.CHATS)
                .document(chatId)
                .collection(FirestorePaths.MESSAGES)
                .document(messageId)
                .delete()
                .await()
        } catch (e: Exception) { }
    }

    // ============================================================
    // CALLS
    // JS: doc(db, "calls", callDocId) - File 8-9 ku theva
    // ============================================================

    suspend fun getCallDocOnce(callDocId: String): Map<String, Any?>? {
        return try {
            val snap = db.collection(FirestorePaths.CALLS)
                .document(callDocId)
                .get()
                .await()
            if (!snap.exists()) null else snap.data
        } catch (_: Exception) {
            null
        }
    }

    suspend fun createCallDoc(callDocId: String, data: Map<String, Any?>) {
        try {
            db.collection(FirestorePaths.CALLS).document(callDocId).set(data).await()
        } catch (e: Exception) { }
    }

    fun listenCallDoc(callDocId: String, onChange: (Map<String, Any?>?) -> Unit): ListenerRegistration {
        return db.collection(FirestorePaths.CALLS)
            .document(callDocId)
            .addSnapshotListener { snap, _ ->
                if (snap == null || !snap.exists()) {
                    onChange(null)
                    return@addSnapshotListener
                }
                onChange(snap.data)
            }
    }


    suspend fun updateCallDoc(callDocId: String, data: Map<String, Any?>) {
        try {
            db.collection(FirestorePaths.CALLS)
                .document(callDocId)
                .set(data, SetOptions.merge())
                .await()
        } catch (_: Exception) { }
    }

    suspend fun deleteCallDoc(callDocId: String) {
        try {
            db.collection(FirestorePaths.CALLS)
                .document(callDocId)
                .delete()
                .await()
        } catch (_: Exception) { }
    }

    suspend fun addIceCandidate(
        callDocId: String,
        role: String,
        candidateData: Map<String, Any?>
    ) {
        try {
            db.collection(FirestorePaths.CALLS)
                .document(callDocId)
                .collection("candidates")
                .add(
                    candidateData + mapOf(
                        "role" to role,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        } catch (_: Exception) { }
    }

    fun listenIceCandidates(
        callDocId: String,
        remoteRole: String,
        onCandidate: (Map<String, Any?>) -> Unit
    ): ListenerRegistration {
        return db.collection(FirestorePaths.CALLS)
            .document(callDocId)
            .collection("candidates")
            .whereEqualTo("role", remoteRole)
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                for (change in snap.documentChanges) {
                    if (change.type == com.google.firebase.firestore.DocumentChange.Type.ADDED) {
                        change.document.data?.let { onCandidate(it) }
                    }
                }
            }
    }

    suspend fun checkPeerOnlineOnce(gemixNum: String): Boolean {
        if (gemixNum.isEmpty()) return false
        return try {
            val snap = db.collection(FirestorePaths.USERS)
                .document(gemixNum)
                .get()
                .await()
            if (!snap.exists()) false
            else snap.getBoolean("online") == true || snap.getBoolean("isOnline") == true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun saveMissedCall(
        peerGemixNum: String,
        callerGemixNum: String,
        callerName: String,
        isVideo: Boolean
    ) {
        if (peerGemixNum.isEmpty()) return
        try {
            db.collection(FirestorePaths.USERS)
                .document(peerGemixNum)
                .collection("missedCalls")
                .add(
                    mapOf(
                        "callerGemixNum" to callerGemixNum,
                        "callerName" to callerName,
                        "isVideo" to isVideo,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        } catch (_: Exception) { }
    }

    // --- Helper: Firestore Document -> ChatMessage ---
    private fun com.google.firebase.firestore.DocumentSnapshot.toChatMessage(chatId: String): ChatMessage {
        val statusRaw = getString("status") ?: "sent"
        val deliveredRaw = getBoolean("delivered") ?: false
        val ts = getTimestamp("createdAt")
        return ChatMessage(
            id = id,
            chatId = chatId,
            senderGemixNum = getString("senderGemixNum") ?: "",
            senderName = getString("senderName") ?: "",
            type = MessageType.from(getString("type")),
            text = getString("text") ?: "",
            caption = getString("caption") ?: "",
            fileUrl = getString("fileUrl") ?: "",
            fileName = getString("fileName") ?: "",
            duration = getString("duration") ?: "0:00",
            forwarded = getBoolean("forwarded") ?: false,
            status = statusRaw,
            delivered = deliveredRaw,
            createdAtMillis = ts?.toDate()?.time ?: 0L
        )
    }

    // Flow version - ViewModel ku theva padum pothu use pannalam
    fun messagesFlow(myGemixNum: String, peerGemixNum: String): Flow<List<ChatMessage>> = callbackFlow {
        val reg = listenMessages(myGemixNum, peerGemixNum) { trySend(it) }
        awaitClose { reg.remove() }
    }
}
