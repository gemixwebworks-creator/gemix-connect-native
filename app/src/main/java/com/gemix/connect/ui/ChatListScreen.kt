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
fun ChatListScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GemixTheme.Bg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(text = "Chats", color = GemixTheme.TextDark, fontSize = 22.sp)
        NeumoChatCard(name = "VIP Contact", msg = "Vanakkam Machi! 🔥")
        NeumoChatCard(name = "Gemix Shop", msg = "Your number activated")
    }
}

@Composable
fun NeumoChatCard(name: String, msg: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(18.dp), spotColor = GemixTheme.DarkShadow)
            .background(GemixTheme.Bg, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(GemixTheme.Bg, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "👤", fontSize = 22.sp)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(text = name, color = GemixTheme.TextDark, fontSize = 15.sp)
            Text(text = msg, color = GemixTheme.TextGrey, fontSize = 12.sp)
        }
    }
}
