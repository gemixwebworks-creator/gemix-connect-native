package com.gemix.connect

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gemix.connect.data.SessionManager
import com.gemix.connect.ui.auth.AuthViewModel
import com.gemix.connect.ui.backup.BackupViewModel
import com.gemix.connect.ui.call.CallScreen
import com.gemix.connect.ui.call.CallState
import com.gemix.connect.ui.call.CallViewModel
import com.gemix.connect.ui.chat.ChatScreen
import com.gemix.connect.ui.chat.ChatViewModel
import com.gemix.connect.ui.notification.GemixNotificationManager
import com.gemix.connect.ui.notification.RingtoneManager
import com.gemix.connect.ui.theme.GemixColors
import com.gemix.connect.utils.neuCard
import com.gemix.connect.utils.neuPressed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppRoute { HOME, CHAT, BACKUP }

class MainActivity : ComponentActivity() {

    private val authVm: AuthViewModel by viewModels()
    private val chatVm: ChatViewModel by viewModels()
    private val callVm: CallViewModel by viewModels()
    private val backupVm: BackupViewModel by viewModels()

    private val ringtonePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            RingtoneManager.setCustomRingtoneUri(this, uri)
            Toast.makeText(this, "Custom ringtone saved", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        GemixNotificationManager.ensureChannels(this)
        handleIncomingIntent(intent)

        setContent {
            val session = remember { SessionManager(applicationContext) }
            val authState by authVm.ui.collectAsState()
            val callState by callVm.ui.collectAsState()
            val backupState by backupVm.ui.collectAsState()
            val profile by session.profileFlow.collectAsState()

            var route by remember { mutableStateOf(AppRoute.HOME) }
            var peerInput by remember { mutableStateOf("") }
            var peerNameInput by remember { mutableStateOf("") }
            var callMinimized by remember { mutableStateOf(false) }

            LaunchedEffect(authState.toast) {
                authState.toast?.let {
                    Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show()
                    authVm.clearToast()
                }
            }
            LaunchedEffect(authState.shopUrl) {
                authState.shopUrl?.let { url ->
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    authVm.clearShopUrl()
                }
            }
            LaunchedEffect(callState.toast) {
                callState.toast?.let {
                    Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show()
                    callVm.clearToast()
                }
            }
            LaunchedEffect(backupState.toast) {
                backupState.toast?.let {
                    Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show()
                    backupVm.clearToast()
                }
            }
            LaunchedEffect(callState.state, callState.showIncomingBanner) {
                if (callState.showIncomingBanner) {
                    callMinimized = false
                    RingtoneManager.playRingtone(this@MainActivity)
                } else if (callState.state == CallState.RINGING) {
                    callMinimized = false
                    RingtoneManager.playCallerTune(this@MainActivity)
                } else if (callState.state == CallState.CONNECTING || callState.state == CallState.CONNECTED) {
                    RingtoneManager.stopCallerTune()
                    RingtoneManager.startCallAudio(this@MainActivity)
                } else if (callState.state == CallState.ENDED || callState.state == CallState.IDLE) {
                    callMinimized = false
                    RingtoneManager.stopAll()
                    RingtoneManager.stopCallAudio(this@MainActivity)
                    GemixNotificationManager.cancelCallNotification(this@MainActivity)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(GemixColors.Background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                if (!authState.isLoggedIn && profile == null) {
                    LoginGateView(
                        name = authState.name,
                        userIdSuffix = authState.userIdSuffix,
                        masterKey = authState.masterKey,
                        gemixNum = authState.gemixNum,
                        error = authState.error,
                        isLoading = authState.isLoading || backupState.isRestoring,
                        onNameChange = authVm::onName,
                        onSuffixChange = authVm::onUserIdSuffix,
                        onMasterKeyChange = authVm::onMasterKey,
                        onOpenShop = authVm::openShop,
                        onLogin = authVm::login,
                        onRestore = {
                            authVm.restoreWithMasterKey { key ->
                                backupVm.restore(key)
                            }
                        }
                    )
                } else {
                    when (route) {
                        AppRoute.HOME -> {
                            HomeDashboardView(
                                profileName = profile?.name ?: authState.name,
                                gemixNum = profile?.gemixNum ?: authState.gemixNum,
                                peerInput = peerInput,
                                peerNameInput = peerNameInput,
                                onPeerInputChange = { raw ->
                                    peerInput = raw.filter { ch -> ch.isDigit() }.take(5)
                                },
                                onPeerNameChange = { peerNameInput = it },
                                onOpenChat = {
                                    val num = peerInput.trim()
                                    if (num.length == 5) {
                                        val peerName = peerNameInput.trim().ifEmpty { "Gemix $num" }
                                        val myNum = profile?.gemixNum ?: authState.gemixNum
                                        val chatId = listOf(myNum, num).sorted().joinToString("_")
                                        chatVm.openChat(chatId, num, peerName)
                                        route = AppRoute.CHAT
                                    } else {
                                        Toast.makeText(this@MainActivity, "Enter 5-digit Gemix number", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onStartVoiceCall = {
                                    val num = peerInput.trim()
                                    if (num.length == 5) {
                                        val peerName = peerNameInput.trim().ifEmpty { "Gemix $num" }
                                        callVm.startCall(num, peerName, isVideo = false)
                                    } else {
                                        Toast.makeText(this@MainActivity, "Enter 5-digit Gemix number", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onStartVideoCall = {
                                    val num = peerInput.trim()
                                    if (num.length == 5) {
                                        val peerName = peerNameInput.trim().ifEmpty { "Gemix $num" }
                                        callVm.startCall(num, peerName, isVideo = true)
                                    } else {
                                        Toast.makeText(this@MainActivity, "Enter 5-digit Gemix number", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onOpenBackup = { route = AppRoute.BACKUP },
                                onLogout = { authVm.logout() }
                            )
                        }

                        AppRoute.CHAT -> {
                            ChatScreen(
                                vm = chatVm,
                                onBack = { route = AppRoute.HOME },
                                onAttach = {
                                    Toast.makeText(this@MainActivity, "Attachments coming soon", Toast.LENGTH_SHORT).show()
                                },
                                onMessageLongPress = { msg ->
                                    chatVm.deleteMessage(msg.id)
                                }
                            )
                        }

                        AppRoute.BACKUP -> {
                            val activeKey = (profile?.masterKey ?: authState.masterKey).trim()
                            BackupSettingsView(
                                masterKey = activeKey,
                                lastBackupTime = backupState.lastBackupTime,
                                isBackingUp = backupState.isBackingUp,
                                isRestoring = backupState.isRestoring,
                                onBackupNow = { backupVm.backupNow(activeKey) },
                                onRestore = { backupVm.restore(activeKey) },
                                onPickRingtone = { ringtonePicker.launch(arrayOf("audio/*")) },
                                onClearRingtone = {
                                    RingtoneManager.clearCustomRingtone(this@MainActivity)
                                    Toast.makeText(this@MainActivity, "Default ringtone restored", Toast.LENGTH_SHORT).show()
                                },
                                onBack = { route = AppRoute.HOME }
                            )
                        }
                    }
                }

                val hasCallUi = callState.showIncomingBanner ||
                    callState.state == CallState.CHECKING ||
                    callState.state == CallState.RINGING ||
                    callState.state == CallState.CONNECTING ||
                    callState.state == CallState.CONNECTED ||
                    callState.state == CallState.OFFLINE

                if (hasCallUi && !callMinimized) {
                    CallScreen(
                        vm = callVm,
                        onAcceptIncoming = {
                            GemixNotificationManager.cancelCallNotification(this@MainActivity)
                            RingtoneManager.stopAll()
                            RingtoneManager.startCallAudio(this@MainActivity)
                            callVm.acceptIncoming()
                        },
                        onDeclineIncoming = {
                            GemixNotificationManager.cancelCallNotification(this@MainActivity)
                            RingtoneManager.stopAll()
                            RingtoneManager.stopCallAudio(this@MainActivity)
                            callVm.declineIncoming()
                        },
                        onEndCall = {
                            RingtoneManager.stopAll()
                            RingtoneManager.stopCallAudio(this@MainActivity)
                            callVm.endCall()
                        },
                        onToggleSpeaker = {
                            val nextSpeaker = !callState.isSpeakerOn
                            callVm.toggleSpeaker()
                            RingtoneManager.setSpeakerMode(this@MainActivity, nextSpeaker)
                        },
                        onMinimize = { callMinimized = true }
                    )
                } else if (hasCallUi && callMinimized) {
                    CallOverlayBar(
                        title = if (callState.showIncomingBanner) callState.incomingCallerName else callState.peerName,
                        subtitle = if (callState.showIncomingBanner) {
                            if (callState.incomingIsVideo) "Incoming Video Call (Tap to expand)" else "Incoming Voice Call (Tap to expand)"
                        } else {
                            "${callState.statusText} • ${callVm.formattedTimer()}"
                        },
                        isIncoming = callState.showIncomingBanner,
                        isMuted = callState.isMuted,
                        isSpeakerOn = callState.isSpeakerOn,
                        onAccept = {
                            callMinimized = false
                            GemixNotificationManager.cancelCallNotification(this@MainActivity)
                            RingtoneManager.stopAll()
                            RingtoneManager.startCallAudio(this@MainActivity)
                            callVm.acceptIncoming()
                        },
                        onDecline = {
                            RingtoneManager.stopAll()
                            RingtoneManager.stopCallAudio(this@MainActivity)
                            if (callState.showIncomingBanner) callVm.declineIncoming() else callVm.endCall()
                        },
                        onToggleMute = callVm::toggleMute,
                        onToggleSpeaker = {
                            val nextSpeaker = !callState.isSpeakerOn
                            callVm.toggleSpeaker()
                            RingtoneManager.setSpeakerMode(this@MainActivity, nextSpeaker)
                        },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(12.dp)
                            .clickable { callMinimized = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        authVm.onResume()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val action = intent?.getStringExtra("gemix_call_action") ?: return
        val peer = intent.getStringExtra("gemix_peer") ?: ""
        when (action) {
            "accept" -> {
                GemixNotificationManager.cancelCallNotification(this)
                RingtoneManager.stopAll()
                RingtoneManager.startCallAudio(this)
                callVm.acceptIncoming()
            }
            "decline" -> {
                GemixNotificationManager.cancelCallNotification(this)
                RingtoneManager.stopAll()
                RingtoneManager.stopCallAudio(this)
                callVm.declineIncoming()
            }
            else -> if (peer.isNotEmpty()) {
                GemixNotificationManager.cancelCallNotification(this)
            }
        }
    }
}

@Composable
private fun LoginGateView(
    name: String,
    userIdSuffix: String,
    masterKey: String,
    gemixNum: String,
    error: String?,
    isLoading: Boolean,
    onNameChange: (String) -> Unit,
    onSuffixChange: (String) -> Unit,
    onMasterKeyChange: (String) -> Unit,
    onOpenShop: () -> Unit,
    onLogin: () -> Unit,
    onRestore: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("GEMIX CONNECT", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = GemixColors.TextDark)
        Text("POWERED BY GEMIXWEBWORKS", fontSize = 11.sp, color = GemixColors.TextGrey)

        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = userIdSuffix,
            onValueChange = onSuffixChange,
            label = { Text("User ID Suffix (G_ auto)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = masterKey,
            onValueChange = onMasterKeyChange,
            label = { Text("Master Key") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(GemixColors.Background)
                .neuPressed()
                .padding(14.dp)
        ) {
            Text(
                text = if (gemixNum.isEmpty()) "5-Digit Gemix Number (Locked)" else "Gemix Number: $gemixNum",
                color = if (gemixNum.isEmpty()) GemixColors.TextGrey else GemixColors.TextDark,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (!error.isNullOrBlank()) {
            Text(error, color = GemixColors.ErrorRed, fontSize = 13.sp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onOpenShop,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = GemixColors.Blue),
                modifier = Modifier.weight(1f)
            ) { Text("Shop") }
            Button(
                onClick = onLogin,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = GemixColors.Blue),
                modifier = Modifier.weight(1f)
            ) { Text(if (isLoading) "..." else "Login") }
        }
        Button(
            onClick = onRestore,
            enabled = !isLoading,
            colors = ButtonDefaults.buttonColors(containerColor = GemixColors.TextDark),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Restore with Master Key") }
    }
}

@Composable
private fun HomeDashboardView(
    profileName: String,
    gemixNum: String,
    peerInput: String,
    peerNameInput: String,
    onPeerInputChange: (String) -> Unit,
    onPeerNameChange: (String) -> Unit,
    onOpenChat: () -> Unit,
    onStartVoiceCall: () -> Unit,
    onStartVideoCall: () -> Unit,
    onOpenBackup: () -> Unit,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(GemixColors.Background)
                .neuCard()
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(profileName.ifEmpty { "Gemix User" }, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = GemixColors.TextDark)
                Text("VIP Number: $gemixNum", fontSize = 13.sp, color = GemixColors.TextGrey)
            }
        }

        OutlinedTextField(
            value = peerInput,
            onValueChange = onPeerInputChange,
            label = { Text("Peer 5-Digit Gemix Number") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = peerNameInput,
            onValueChange = onPeerNameChange,
            label = { Text("Peer Name (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = onOpenChat,
            colors = ButtonDefaults.buttonColors(containerColor = GemixColors.Blue),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Open Chat") }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onStartVoiceCall,
                colors = ButtonDefaults.buttonColors(containerColor = GemixColors.Blue),
                modifier = Modifier.weight(1f)
            ) { Text("Voice Call") }
            Button(
                onClick = onStartVideoCall,
                colors = ButtonDefaults.buttonColors(containerColor = GemixColors.Blue),
                modifier = Modifier.weight(1f)
            ) { Text("Video Call") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onOpenBackup,
                colors = ButtonDefaults.buttonColors(containerColor = GemixColors.TextDark),
                modifier = Modifier.weight(1f)
            ) { Text("Backup & Ringtone") }
            Button(
                onClick = onLogout,
                colors = ButtonDefaults.buttonColors(containerColor = GemixColors.ErrorRed),
                modifier = Modifier.weight(1f)
            ) { Text("Logout") }
        }
    }
}

@Composable
private fun BackupSettingsView(
    masterKey: String,
    lastBackupTime: Long,
    isBackingUp: Boolean,
    isRestoring: Boolean,
    onBackupNow: () -> Unit,
    onRestore: () -> Unit,
    onPickRingtone: () -> Unit,
    onClearRingtone: () -> Unit,
    onBack: () -> Unit
) {
    val formattedDate = remember(lastBackupTime) {
        if (lastBackupTime <= 0L) "Never"
        else SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(lastBackupTime))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("← Back", color = GemixColors.Blue, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { onBack() })
        Text("Backup & Ringtone", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = GemixColors.TextDark)
        Text("Last Backup: $formattedDate", fontSize = 13.sp, color = GemixColors.TextGrey)
        Text(
            text = if (masterKey.isEmpty()) "Master Key not set" else "Master Key ready",
            fontSize = 12.sp,
            color = GemixColors.TextGrey
        )

        Button(
            onClick = onBackupNow,
            enabled = !isBackingUp && !isRestoring,
            colors = ButtonDefaults.buttonColors(containerColor = GemixColors.Blue),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (isBackingUp) "Backing up..." else "Backup Now") }

        Button(
            onClick = onRestore,
            enabled = !isBackingUp && !isRestoring,
            colors = ButtonDefaults.buttonColors(containerColor = GemixColors.TextDark),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (isRestoring) "Restoring..." else "Restore Now") }

        Button(
            onClick = onPickRingtone,
            colors = ButtonDefaults.buttonColors(containerColor = GemixColors.Blue),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Choose Custom Ringtone") }

        Button(
            onClick = onClearRingtone,
            colors = ButtonDefaults.buttonColors(containerColor = GemixColors.TextGrey),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Reset Ringtone") }
    }
}

@Composable
private fun CallOverlayBar(
    title: String,
    subtitle: String,
    isIncoming: Boolean,
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(GemixColors.Background)
            .neuCard()
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title.ifEmpty { "Gemix Call" }, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = GemixColors.TextDark)
            Text(subtitle, fontSize = 12.sp, color = GemixColors.TextGrey)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isIncoming) {
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = GemixColors.TickRead)
                    ) { Text("Accept") }
                } else {
                    Button(onClick = onToggleMute) { Text(if (isMuted) "Unmute" else "Mute") }
                    Button(onClick = onToggleSpeaker) { Text(if (isSpeakerOn) "Earpiece" else "Speaker") }
                }
                Button(
                    onClick = onDecline,
                    colors = ButtonDefaults.buttonColors(containerColor = GemixColors.ErrorRed)
                ) { Text(if (isIncoming) "Decline" else "End") }
            }
        }
    }
}
