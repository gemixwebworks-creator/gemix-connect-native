package com.gemix.connect.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gemix.connect.data.model.ChatMessage
import com.gemix.connect.data.model.TickStatus
import com.gemix.connect.ui.theme.GemixColors
import com.gemix.connect.utils.neuBlueButton
import com.gemix.connect.utils.neuCard
import com.gemix.connect.utils.neuCircle
import com.gemix.connect.utils.neuInset
import com.gemix.connect.utils.neuPressed

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    vm: ChatViewModel,
    onBack: () -> Unit,
    onAttach: () -> Unit,
    onMessageLongPress: (ChatMessage) -> Unit
) {
    val state by vm.ui.collectAsState()
    val listState = rememberLazyListState()
    var selectedForDelete by remember { mutableStateOf<ChatMessage?>(null) }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GemixColors.Background)
    ) {
        // Header - Peer Name & Online Status
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .neuCircle()
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Text("←", fontSize = 18.sp, color = GemixColors.TextDark, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.peerName.ifEmpty { "Chat" },
                    color = GemixColors.TextDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = if (state.peerOnline) "Online" else "Offline",
                    color = if (state.peerOnline) GemixColors.TickRead else GemixColors.TextGrey,
                    fontSize = 12.sp
                )
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(state.messages, key = { it.id }) { msg ->
                val isMine = state.peerGemixNum.isEmpty() || msg.senderGemixNum != state.peerGemixNum
                val tick = msg.tick
                val tickColor = when (tick) {
                    TickStatus.SENT -> GemixColors.TickSent
                    TickStatus.DELIVERED -> GemixColors.TickDelivered
                    TickStatus.READ -> GemixColors.TickRead
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 280.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .then(
                                if (isMine) {
                                    Modifier.neuBlueButton(bg = GemixColors.Blue)
                                } else {
                                    Modifier.neuCard()
                                }
                            )
                            .combinedClickable(
                                onClick = {
                                    if (selectedForDelete?.id == msg.id) {
                                        selectedForDelete = null
                                    }
                                },
                                onLongClick = {
                                    selectedForDelete = msg
                                    onMessageLongPress(msg)
                                }
                            )
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (msg.forwarded) {
                                Text(
                                    text = "Forwarded",
                                    fontSize = 11.sp,
                                    color = if (isMine) Color.White.copy(alpha = 0.8f) else GemixColors.TextGrey
                                )
                            }
                            if (msg.text.isNotEmpty()) {
                                Text(
                                    text = msg.text,
                                    color = if (isMine) Color.White else GemixColors.TextDark,
                                    fontSize = 14.sp
                                )
                            }
                            if (msg.caption.isNotEmpty()) {
                                Text(
                                    text = msg.caption,
                                    fontSize = 12.sp,
                                    color = if (isMine) Color.White.copy(alpha = 0.9f) else GemixColors.TextGrey
                                )
                            }
                            if (isMine) {
                                Row(
                                    modifier = Modifier.align(Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = tick.glyph,
                                        color = tickColor,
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

        // Input Bar - Draft TextField + Attach + Send
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .neuPressed()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (state.draft.isEmpty()) {
                    Text(
                        text = "Type a message...",
                        color = GemixColors.TextHint,
                        fontSize = 14.sp
                    )
                }
                BasicTextField(
                    value = state.draft,
                    onValueChange = vm::onDraft,
                    singleLine = false,
                    maxLines = 4,
                    textStyle = TextStyle(color = GemixColors.TextDark, fontSize = 14.sp),
                    cursorBrush = SolidColor(GemixColors.Blue),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .neuInset()
                    .clickable { onAttach() },
                contentAlignment = Alignment.Center
            ) {
                Text("📎", fontSize = 18.sp)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .neuBlueButton(bg = GemixColors.Blue)
                    .clickable { vm.sendText() },
                contentAlignment = Alignment.Center
            ) {
                Text("➤", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
