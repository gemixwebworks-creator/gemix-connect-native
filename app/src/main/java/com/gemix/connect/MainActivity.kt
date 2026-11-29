package com.gemix.connect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import com.gemix.connect.ui.GemixTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GemixHome()
        }
    }
}

@Composable
fun GemixHome() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GemixTheme.Bg)
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeumoCircleBtn(text = "🏠")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NeumoCircleBtn(text = "👤")
                NeumoCircleBtn(text = "+")
            }
        }
        Spacer(modifier = Modifier.height(30.dp))
        Text(text = "GEMIX CONNECT", color = GemixTheme.TextDark, fontSize = 26.sp)
        Text(text = "Neomorphic + Gold VIP Style Ready!", color = GemixTheme.TextGrey, fontSize = 14.sp)
    }
}

@Composable
fun NeumoCircleBtn(text: String) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .shadow(6.dp, CircleShape, spotColor = GemixTheme.DarkShadow)
            .shadow(6.dp, CircleShape, spotColor = Color.White)
            .background(GemixTheme.Bg, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, fontSize = 20.sp)
    }
}
