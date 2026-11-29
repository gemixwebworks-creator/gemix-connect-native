package com.gemix.connect.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CallScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GemixTheme.Bg)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(modifier = Modifier.height(30.dp))
            Text(text = "VIP Contact", color = GemixTheme.TextDark, fontSize = 24.sp)
            Text(text = "Calling...", color = GemixTheme.Blue, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(30.dp))
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .shadow(8.dp, CircleShape, spotColor = GemixTheme.DarkShadow)
                    .background(GemixTheme.Bg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "V", color = GemixTheme.Blue, fontSize = 42.sp)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CallBtn(text = "🎤", label = "Mute")
            CallBtn(text = "➕", label = "Add")
            CallBtn(text = "📵", label = "End", isEnd = true)
            CallBtn(text = "🔊", label = "Speaker")
        }
    }
}

@Composable
fun CallBtn(text: String, label: String, isEnd: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .shadow(6.dp, CircleShape, spotColor = GemixTheme.DarkShadow)
                .background(if (isEnd) GemixTheme.Red else GemixTheme.Bg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = text, fontSize = 22.sp, color = Color.White)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = label, color = if (isEnd) GemixTheme.Red else GemixTheme.TextGrey, fontSize = 11.sp)
    }
}
