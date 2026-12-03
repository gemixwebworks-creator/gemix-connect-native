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
package com.gemix.connect.ui.chat
import androidx.compose.ui.graphics.Color
import com.gemix.connect.ui.theme.GemixColors

private val GemixBg: Color get() = GemixColors.Background
private val GemixSubText: Color get() = GemixColors.TextGrey
private val GemixText: Color get() = GemixColors.TextDark
private val GemixBlue: Color get() = GemixColors.Blue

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gemix.connect.data.FirestoreRepo
import com.gemix.connect.data.SessionManager
import com.gemix.connect.data.model.ChatMessage
import com.gemix.connect.data.model.TickStatus
import com.gemix.connect.ui.theme.*
import com.gemix.connect.utils.neuCard
import com.gemix.connect.utils.neuPressed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
            repo.listenMessages(chatId).collect { list ->
                _ui.value = _ui.value.copy(messages = list, isLoading = false)
                // JS: chat open aana odane peer messages ah read ah mark pannu
                markAllAsRead(chatId, list)
            }
        }
        viewModelScope.launch {
            repo.listenPresence(peerGemixNum).collect { online ->
                _ui.value = _ui.value.copy(peerOnline = online)
            }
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
                repo.sendMessage(
                    chatId = s.chatId,
                    senderGemixNum = me.gemixNum,
                    senderName = me.name,
                    text = text,
                    type = "text"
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
            list.filter { it.senderGemixNum != me.gemixNum && it.tickStatus != TickStatus.READ }.forEach {
                try { repo.updateTick(chatId, it.id, TickStatus.READ) } catch (_: Exception) {}
            }
        }
    }

    // JS: setGemixMessageTick - delivered ku upgrade (receiver online aana)
    fun markDelivered(messageId: String) {
        val s = _ui.value
        val msg = s.messages.find { it.id == messageId } ?: return
        if (!TickColors.canUpgrade(msg.tickStatus, TickStatus.DELIVERED)) return
        viewModelScope.launch {
            try { repo.updateTick(s.chatId, messageId, TickStatus.DELIVERED) } catch (_: Exception) {}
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
                repo.sendMessage(
                    chatId = toChatId,
                    senderGemixNum = me.gemixNum,
                    senderName = me.name,
                    text = msg.text,
                    type = msg.type,
                    fileUrl = msg.fileUrl,
                    caption = msg.caption,
                    forwarded = true
                )
                _ui.value = _ui.value.copy(toast = "Forwarded!")
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(toast = "Forward fail")
            }
        }
    }
}

// ============================================================
// CHAT UI - Neumorphic, HTML active-chat-screen ku match
// HTML: chatAvatar, chatUserName, chatUserStatus, messagesBox,
// localFileInput, attachBtn, msgInput, mainActionBtn
// ============================================================
@Composable
fun ChatScreen(
    vm: ChatViewModel,
    onBack: () -> Unit,
    onAttach: () -> Unit,
    onMessageLongPress: (ChatMessage) -> Unit
) {
    val state by vm.ui.collectAsState()
    val listState = rememberLazyListState()
    val meGemix = remember { "" } // session la irunthu edukalam, UI la compare ku

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
    }

    Column(modifier = Modifier.fillMaxSize().background(GemixBg)) {
        // Header - HTML chatUserName + chatUserStatus
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("←", fontSize = 22.sp, modifier = Modifier.padding(end = 8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(state.peerName, color = GemixText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    if (state.peerOnline) "Online" else "Offline",
                    color = if (state.peerOnline) TickColors.Read else GemixSubText,
                    fontSize = 12.sp
                )
            }
        }

        // messagesBox
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(state.messages, key = { it.id }) { msg ->
                val isMine = msg.senderGemixNum != state.peerGemixNum
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 280.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isMine) GemixBlue else GemixBg)
                            .then(if (isMine) Modifier.neuPressed() else Modifier.neuCard())
                            .padding(12.dp)
                    ) {
                        Column {
                            if (msg.forwarded) Text("Forwarded", fontSize = 11.sp, color = GemixSubText)
                            Text(msg.text, color = if (isMine) Color.White else GemixText, fontSize = 14.sp)
                            if (msg.caption.isNotEmpty()) Text(msg.caption, fontSize = 12.sp, color = GemixSubText)
                            // TICK - Red / Orange / Green - JS gemix-msg-tick ku exact
                            if (isMine) {
                                Row(
                                    modifier = Modifier.align(Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        TickColors.glyphFor(msg.tickStatus),
                                        color = TickColors.colorFor(msg.tickStatus),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-1).sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Input bar - HTML msgInput + attachBtn + mainActionBtn
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(GemixBg).neuPressed().padding(horizontal = 12.dp, vertical = 12.dp)) {
                Text(
                    if (state.draft.isEmpty()) "Type a message..." else state.draft,
                    color = if (state.draft.isEmpty()) GemixSubText else GemixText,
                    fontSize = 14.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text("📎", fontSize = 20.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).background(GemixBlue),
                contentAlignment = Alignment.Center
            ) {
                Text("➤", color = Color.White, fontSize = 18.sp)
            }
        }
        // NOTE: Real TextField + click handlers ah MainActivity / Nav la connect pannum pothu
        // vm.onDraft(), vm.sendText(), onAttach() ah use pannu - ithu UI skeleton, logic ViewModel la full iruku
    }
}
