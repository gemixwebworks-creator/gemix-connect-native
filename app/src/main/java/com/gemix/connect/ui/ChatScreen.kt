package com.gemix.connect.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ChatScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GemixTheme.Bg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text = "VIP Contact", color = GemixTheme.TextDark, fontSize = 18.sp)
        // Received msg
        MsgBubble(text = "Hi Machi!", isSent = false, tick = "")
        // Sent - Single Tick
        MsgBubble(text = "Vanakkam!", isSent = true, tick = "✓")
        // Sent - Double Tick
        MsgBubble(text = "Call pannalama?", isSent = true, tick = "✓✓")
        // Sent - Blue Tick (Read)
        MsgBubble(text = "Neomorphic Native Ready!", isSent = true, tick = "✓✓", isRead = true)
    }
}

@Composable
fun MsgBubble(text: String, isSent: Boolean, tick: String, isRead: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isSent) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .shadow(4.dp, RoundedCornerShape(16.dp), spotColor = GemixTheme.DarkShadow)
                .background(if (isSent) GemixTheme.Blue else GemixTheme.Bg, RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = text,
                    color = if (isSent) Color.White else GemixTheme.TextDark,
                    fontSize = 14.sp
                )
                if (tick.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tick,
                        color = if (isRead) GemixTheme.Green else Color.White,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
