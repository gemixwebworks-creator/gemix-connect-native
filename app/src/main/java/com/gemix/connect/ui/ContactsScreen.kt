package com.gemix.connect.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ContactsScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GemixTheme.Bg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(text = "Add New Contact", color = GemixTheme.TextDark, fontSize = 22.sp)
        NeumoInputField(label = "NAME", hint = "Enter VIP Name")
        NeumoInputField(label = "GEMIX NUMBER (5 DIGITS)", hint = "Enter 5-digit ID")
        NeumoInputField(label = "NOTE", hint = "Add a private note...")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(6.dp, RoundedCornerShape(18.dp), spotColor = GemixTheme.DarkShadow)
                .background(GemixTheme.Blue, RoundedCornerShape(18.dp))
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "Save Contact", color = GemixTheme.LightShadow, fontSize = 15.sp)
        }
    }
}

@Composable
fun NeumoInputField(label: String, hint: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = label, color = GemixTheme.TextGrey, fontSize = 11.sp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(14.dp), spotColor = GemixTheme.DarkShadow)
                .background(GemixTheme.Bg, RoundedCornerShape(14.dp))
                .padding(14.dp)
        ) {
            Text(text = hint, color = GemixTheme.TextLight, fontSize = 13.sp)
        }
    }
}
