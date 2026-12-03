package com.gemix.connect.ui.chat

import androidx.compose.ui.graphics.Color
import com.gemix.connect.ui.theme.GemixColors
import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gemix.connect.data.FirestoreRepo
import com.gemix.connect.data.SessionManager
import com.gemix.connect.data.model.ActiveChatPeer
import com.gemix.connect.data.model.ChatMessage
import com.gemix.connect.data.model.GemixProfile
import com.gemix.connect.data.model.TickStatus
import com.gemix.connect.ui.theme.*
import com.gemix.connect.utils.neuCard
import com.gemix.connect.utils.neuPressed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// ============================================================
// GEMIX CONNECT - NATIVE RESTART - FILE 8 / 11
// Path: app/src/main/java/com/gemix/connect/ui/chat/ChatViewModel.kt
// + ChatScreen.kt (same folder la 2 files ah vechuko, illa ithula serthu vechuko)
// Source: nee anupina NEW app.js - Chat + Tick Red/Orange/Green
// ============================================================
// Ithu mattum paste pannu. File 1-7 ah thodathe.
// Adutha file: File 9 - Call + Video Call
// ============================================================
// Web JS mapping (exact):
// - TICK_RANK = { sent:1, delivered:2, read:3 } - downgrade aagave koodathu
// - TICK_GLYPH: sent="✓", delivered="✓✓", read="✓✓"
// - CSS: .gemix-msg-tick[data-tick="sent"] = grey, delivered = white,
//   read = #38bdf8 (Web blue) -> NATIVE: nee sonna maari Red/Orange/Green
//   sent = RED #FF4B5C, delivered = ORANGE #FF8C00, read = GREEN #2ECC71
// - sendMessage() -> sendText()
// - chats/{chatId}/messages -> FirestoreRepo la same path
// - forward, delete, copy, download -> ChatViewModel la
// ============================================================

private val GemixBg: Color get() = GemixColors.Background
private val GemixSubText: Color get() = GemixColors.TextGrey
private val GemixText: Color get() = GemixColors.TextDark
private val GemixBlue: Color get() = GemixColors.Blue


// ============================================================
// TICK - NEE SONNA MAARI MATTUM: Red / Orange / Green
// sent=1, delivered=2, read=3 - rank maatha koodathu
// ============================================================
object TickColors {
    val Sent = Color(0xFFFF4B5C)      // Single tick - RED
    val Delivered = Color(0xFFFF8C00)  // Double tick - ORANGE
    val Read = Color(0xFF2ECC71)       // Read tick - GREEN
    fun colorFor(status: TickStatus): Color = when (status) {
        TickStatus.SENT -> Sent
        TickStatus.DELIVERED -> Delivered
        TickStatus.READ -> Read
    }
    fun glyphFor(status: TickStatus): String = when (status) {
        TickStatus.SENT -> "✓"
        TickStatus.DELIVERED -> "✓✓"
        TickStatus.READ -> "✓✓"
    }
    // JS persistTickStatus: nextRank >= prevRank na mattum update
    fun canUpgrade(prev: TickStatus, next: TickStatus): Boolean = next.rank >= prev.rank
}

data class ChatUiState(
    val chatId: String = "",
    val peerGemixNum: String = "",
    val peerName: String = "",
    val peerOnline: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
    val draft: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val toast: String? = null
)

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    private val session = SessionManager(app.applicationContext)
    private val repo = FirestoreRepo()
    private val _ui = MutableStateFlow(ChatUiState())
    val ui: StateFlow<ChatUiState> = _ui.asStateFlow()

    fun openChat(chatId: String, peerGemixNum: String, peerName: String) {
        _ui.value = _ui.value.copy(chatId = chatId, peerGemixNum = peerGemixNum, peerName = peerName, isLoading = true)
        viewModelScope.launch {
            // JS startCloudListeners: messages snapshot
            val myNum = session.currentProfile?.gemixNum ?: ""
            repo.messagesFlow(myNum, peerGemixNum).collect { list ->
                _ui.value = _ui.value.copy(messages = list, isLoading = false)
                // JS: chat open aana odane peer messages ah read ah mark pannu
                markAllAsRead(chatId, list)
            }
        }
        val presenceReg = repo.listenPeerPresence(peerGemixNum) { presence ->
            _ui.value = _ui.value.copy(peerOnline = presence.online)
        }
    }

    fun onDraft(v: String) { _ui.value = _ui.value.copy(draft = v) }
    fun clearToast() { _ui.value = _ui.value.copy(toast = null) }

    // JS sendMessage() - text mattum, media File 8 la illa, File 9/10 la varum
    fun sendText() {
        val s = _ui.value
        val text = s.draft.trim()
        if (text.isEmpty()) return
        val me = session.currentProfile ?: return
        viewModelScope.launch {
            _ui.value = _ui.value.copy(draft = "")
            try {
                repo.sendTextMessage(
                    myProfile = me,
                    peer = ActiveChatPeer(name = s.peerName, gemixId = s.peerGemixNum),
                    text = text,
                    initialTick = TickStatus.SENT
                )
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(toast = "Send fail - check network", draft = text)
            }
        }
    }

    // JS: delivered -> read upgrade, rank check oda
    private fun markAllAsRead(chatId: String, list: List<ChatMessage>) {
        val me = session.currentProfile ?: return
        viewModelScope.launch {
            list.filter { it.senderGemixNum != me.gemixNum && it.tick != TickStatus.READ }.forEach {
                try { repo.markRead(chatId, it.id) } catch (_: Exception) {}
            }
        }
    }

    // JS: setGemixMessageTick - delivered ku upgrade (receiver online aana)
    fun markDelivered(messageId: String) {
        val s = _ui.value
        val msg = s.messages.find { it.id == messageId } ?: return
        if (!TickColors.canUpgrade(msg.tick, TickStatus.DELIVERED)) return
        viewModelScope.launch {
            try { repo.markDelivered(s.chatId, messageId) } catch (_: Exception) {}
        }
    }

    // JS msgActionModal: copy / download / delete / forward
    fun deleteMessage(messageId: String) {
        val s = _ui.value
        viewModelScope.launch {
            try { repo.deleteMessage(s.chatId, messageId) } catch (e: Exception) {
                _ui.value = _ui.value.copy(toast = "Delete fail")
            }
        }
    }

    fun forwardMessage(messageId: String, toChatId: String) {
        val s = _ui.value
        val msg = s.messages.find { it.id == messageId } ?: return
        val me = session.currentProfile ?: return
        viewModelScope.launch {
            try {
                repo.forwardMessage(
                    myProfile = me,
                    targetPeerGemixId = toChatId,
                    original = msg
                )
                _ui.value = _ui.value.copy(toast = "Forwarded!")
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(toast = "Forward fail")
            }
        }
    }
}

// ============================================================
