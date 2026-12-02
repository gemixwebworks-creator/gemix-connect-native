// ============================================================
// GEMIX CONNECT - NATIVE RESTART - FILE 1 / 11
// Path: app/src/main/java/com/gemix/connect/MainActivity.kt
// Source verified: index.html (19713 chars) + style.css (40423 chars) + app.js (129703 chars, 3467 lines)
// Un skeleton structure - ithu thaan base, vera folder add panna maatom
//
//   app/src/main/java/com/gemix/connect/
//   ├── MainActivity.kt            <- ITHU FILE 1
//   ├── ui/ ChatListScreen, ChatScreen, CallScreen, ContactsScreen
//   ├── viewmodel/ ChatViewModel, CallViewModel
//   ├── service/ CallService, FCMService
//   ├── webrtc/ WebRTCManager
//   ├── data/ ChatRepository
//   └── utils/
//
// RULE: Itha mattum first paste pannu. Vera file ippo vendaam.
// Build success aana aprom "OK" nu sollu, aprom File 2 - utils/Theme.kt tharuven.
// ============================================================
package com.gemix.connect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // STEP 1 TEST: MainActivity mattum work aagutha nu paakkurom.
            // LoginScreen / ChatListScreen vantha aprom inga NavHost ah maathuvom.
            // Ippo ithu mattum iruntha pothum - Build success aaganum.
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Gemix Connect - Native Restart OK")
            }
        }
    }
}
