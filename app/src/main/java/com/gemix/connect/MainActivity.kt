package com.gemix.connect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

val NeumoBg = Color(0xFFEDF1F8)
val TextPrimary = Color(0xFF222835)
val TextSecondary = Color(0xFF555B68)
val TextMuted = Color(0xFF6C7382)
val AccentBlue = Color(0xFF4285D4)
val ShadowDark = Color(0xFFC8CED8)
val ShadowLight = Color(0xFFFFFFFF)
val GoldBorder = Color(0xFFD4AF37)
val GoldBright = Color(0xFFFFD700)
val ErrorRed = Color(0xFFFF4B5C)

enum class GemixBorderTheme(val color: Color, val label: String) {
    GOLD(GoldBorder, "Gold"),
    SKY(Color(0xFF38BDF8), "Sky"),
    PINK(Color(0xFFF9A8D4), "Pink"),
    RED(Color(0xFFEF4444), "Red"),
    BLACK(Color(0xFF090D16), "Black"),
    WHITE(Color(0xFFFFFFFF), "White"),
    PURPLE(Color(0xFFC084FC), "Purple")
}

enum class ScreenTab {
    HOME, PROFILE, CALL, CHAT, VIDEO
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GemixConnectApp()
        }
    }
}

@Composable
fun GemixConnectApp() {
    var currentTab by remember { mutableStateOf(ScreenTab.HOME) }
    var borderTheme by remember { mutableStateOf(GemixBorderTheme.GOLD) }
    var showAddContactDialog by remember { mutableStateOf(false) }

    // App open panninathum Login Modal open aagura maathiri true-nu vachirukken
    var showLoginModal by remember { mutableStateOf(true) }

    // Saved profile state
    var userName by remember { mutableStateOf("YOUR INFO") }
    var userIdSuffix by remember { mutableStateOf("") }
    var gemixNumber by remember { mutableStateOf("—") }
    var hasMasterKey by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(NeumoBg),
        containerColor = NeumoBg,
        topBar = {
            GemixTopBar(
                currentTab = currentTab,
                borderColor = borderTheme.color,
                onHomeClick = { currentTab = ScreenTab.HOME },
                onProfileClick = { currentTab = ScreenTab.PROFILE },
                onAddClick = { showAddContactDialog = true }
            )
        },
        bottomBar = {
            GemixBottomBar(
                currentTab = currentTab,
                borderColor = borderTheme.color,
                onSelectTab = { currentTab = it }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
        ) {
            when (currentTab) {
                ScreenTab.HOME -> HomeScreenContent()
                ScreenTab.PROFILE -> ProfileScreenContent(
                    profileName = userName,
                    userIdText = if (userIdSuffix.isBlank()) "—" else "G_$userIdSuffix",
                    gemixNumText = gemixNumber,
                    hasMasterKey = hasMasterKey,
                    borderTheme = borderTheme,
                    onEditLoginClick = { showLoginModal = true },
                    onSelectTheme = { borderTheme = it }
                )
                ScreenTab.CALL -> PlaceholderListScreen(
                    title = "Calls",
                    icon = "📞",
                    emptyTitle = "No Contacts Yet",
                    emptySubtitle = "Tap + at the top right to add a VIP contact",
                    borderColor = borderTheme.color
                )
                ScreenTab.CHAT -> PlaceholderListScreen(
                    title = "Chats",
                    icon = "💬",
                    emptyTitle = "No Chats Yet",
                    emptySubtitle = "Add a contact using + to start messaging",
                    borderColor = borderTheme.color
                )
                ScreenTab.VIDEO -> PlaceholderListScreen(
                    title = "Video Call",
                    icon = "🎥",
                    emptyTitle = "No Video Contacts",
                    emptySubtitle = "Add contacts via + to start a private PiP video call",
                    borderColor = borderTheme.color
                )
            }
        }

        if (showLoginModal) {
            UserLoginDialog(
                borderColor = borderTheme.color,
                initialName = if (userName == "YOUR INFO") "" else userName,
                initialSuffix = userIdSuffix,
                onShopClick = {
                    // Shop flow hookup pannikkalaam
                    showLoginModal = false
                },
                onEnterConnect = { enteredName, enteredSuffix, enteredKey ->
                    userName = enteredName.ifBlank { "VIP USER" }
                    userIdSuffix = enteredSuffix
                    if (enteredKey.isNotBlank()) hasMasterKey = true
                    if (gemixNumber == "—") gemixNumber = "LOCKED"
                    showLoginModal = false
                },
                onRestoreWithMasterKey = { enteredKey ->
                    if (enteredKey.isNotBlank()) {
                        hasMasterKey = true
                        if (userName == "YOUR INFO") userName = "VIP USER"
                        showLoginModal = false
                    }
                }
            )
        }

        if (showAddContactDialog) {
            AddContactDialog(
                borderColor = borderTheme.color,
                onDismiss = { showAddContactDialog = false }
            )
        }
    }
}

@Composable
fun UserLoginDialog(
    borderColor: Color,
    initialName: String,
    initialSuffix: String,
    onShopClick: () -> Unit,
    onEnterConnect: (name: String, suffix: String, masterKey: String) -> Unit,
    onRestoreWithMasterKey: (masterKey: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var userIdSuffix by remember { mutableStateOf(initialSuffix) }
    var masterKey by remember { mutableStateOf("") }
    var gemixNum by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { /* Login modal dismiss aagama irukka */ }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .shadow(12.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.25f))
                .clip(RoundedCornerShape(24.dp))
                .background(NeumoBg)
                .border(BorderStroke(2.dp, borderColor), RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: 💎 USER LOGIN + 🛒
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "💎 USER LOGIN",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(NeumoBg)
                        .border(BorderStroke(1.5.dp, borderColor), CircleShape)
                        .clickable { onShopClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("🛒", fontSize = 18.sp)
                }
            }

            // PROFILE PICTURE picker preview box
            Text("PROFILE PICTURE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(NeumoBg)
                    .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(18.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(NeumoBg)
                        .border(BorderStroke(1.5.dp, borderColor), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("👤", fontSize = 20.sp, color = AccentBlue)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(NeumoBg)
                            .border(BorderStroke(1.5.dp, borderColor), RoundedCornerShape(20.dp))
                            .clickable { /* Avatar file picker hookup pannikkalaam */ }
                            .padding(vertical = 8.dp, horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Select from Device",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AccentBlue
                        )
                    }
                    Text(
                        text = "Upload local image for avatar",
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                }
            }

            // NAME
            Text("NAME", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    showError = false
                },
                placeholder = { Text("Enter your VIP Name", fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // USER ID (STARTS WITH G_)
            Text("USER ID (STARTS WITH G_)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(NeumoBg)
                    .border(BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "G_",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AccentBlue,
                    modifier = Modifier.padding(end = 4.dp)
                )
                TextField(
                    value = userIdSuffix,
                    onValueChange = {
                        userIdSuffix = it
                        showError = false
                    },
                    placeholder = { Text("letters, numbers, special chars...", fontSize = 13.sp) },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

            // MASTER KEY
            Text("MASTER KEY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
            OutlinedTextField(
                value = masterKey,
                onValueChange = {
                    masterKey = it
                    showError = false
                },
                placeholder = { Text("Enter your secret Master Key", fontSize = 13.sp) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // GEMIX NUMBER (5 DIGITS - LOCKED)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("GEMIX NUMBER (5 DIGITS)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                Text("🔒 LOCKED • BUY VIA 🛒", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
            }
            OutlinedTextField(
                value = gemixNum,
                onValueChange = { },
                readOnly = true,
                enabled = false,
                placeholder = { Text("Auto-fills after Shop Activation", fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (showError) {
                Text(
                    text = "Please fill all fields properly!",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ErrorRed
                )
            }

            // Enter Gemix Connect
            Button(
                onClick = {
                    if (name.isBlank() || userIdSuffix.isBlank() || masterKey.isBlank()) {
                        showError = true
                    } else {
                        onEnterConnect(name.trim(), userIdSuffix.trim(), masterKey)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White),
                border = BorderStroke(1.5.dp, GoldBright),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Text("Enter Gemix Connect", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 4.dp))
            }

            // use Master Key to login
            Button(
                onClick = {
                    if (masterKey.isBlank()) {
                        showError = true
                    } else {
                        onRestoreWithMasterKey(masterKey)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeumoBg, contentColor = AccentBlue),
                border = BorderStroke(1.5.dp, borderColor),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("🔑  use Master Key to login", fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}

@Composable
fun NeumoCircleButton(
    text: String,
    borderColor: Color,
    isActive: Boolean = false,
    size: Int = 46,
    fontSize: Int = 20,
    onClick: () -> Unit
) {
    val activeBorder = if (isActive) GoldBright else borderColor
    Box(
        modifier = Modifier
            .size(size.dp)
            .shadow(
                elevation = if (isActive) 2.dp else 6.dp,
                shape = CircleShape,
                ambientColor = ShadowDark,
                spotColor = ShadowDark
            )
            .clip(CircleShape)
            .background(if (isActive) ShadowLight.copy(alpha = 0.65f) else NeumoBg)
            .border(BorderStroke(1.5.dp, activeBorder), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = fontSize.sp,
            color = if (isActive) AccentBlue else TextPrimary
        )
    }
}

@Composable
fun GemixTopBar(
    currentTab: ScreenTab,
    borderColor: Color,
    onHomeClick: () -> Unit,
    onProfileClick: () -> Unit,
    onAddClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NeumoCircleButton(
            text = "🏠",
            borderColor = borderColor,
            isActive = currentTab == ScreenTab.HOME,
            onClick = onHomeClick
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NeumoCircleButton(
                text = "👤",
                borderColor = borderColor,
                isActive = currentTab == ScreenTab.PROFILE,
                onClick = onProfileClick
            )
            NeumoCircleButton(
                text = "+",
                borderColor = borderColor,
                fontSize = 22,
                onClick = onAddClick
            )
        }
    }
}

@Composable
fun HomeScreenContent() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(84.dp)) {
            val w = size.width
            val h = size.height

            val rightFacet = Path().apply {
                moveTo(w * 0.50f, h * 0.08f)
                lineTo(w * 0.88f, h * 0.35f)
                lineTo(w * 0.50f, h * 0.92f)
                close()
            }
            val leftFacet = Path().apply {
                moveTo(w * 0.50f, h * 0.08f)
                lineTo(w * 0.50f, h * 0.92f)
                lineTo(w * 0.12f, h * 0.35f)
                close()
            }
            val topFacet = Path().apply {
                moveTo(w * 0.50f, h * 0.08f)
                lineTo(w * 0.88f, h * 0.35f)
                lineTo(w * 0.50f, h * 0.50f)
                close()
            }

            drawPath(rightFacet, color = Color(0xFF73B8FF))
            drawPath(leftFacet, color = Color(0xFF4285D4))
            drawPath(topFacet, color = Color(0xFFB6E0FF))
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "GEMIX CONNECT",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "made for\nVIP'S",
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ProfileScreenContent(
    profileName: String,
    userIdText: String,
    gemixNumText: String,
    hasMasterKey: Boolean,
    borderTheme: GemixBorderTheme,
    onEditLoginClick: () -> Unit,
    onSelectTheme: (GemixBorderTheme) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "My Profile",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(NeumoBg)
                    .border(BorderStroke(1.5.dp, borderTheme.color), RoundedCornerShape(20.dp))
                    .clickable { onEditLoginClick() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text("EDIT LOGIN", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(24.dp), ambientColor = ShadowDark, spotColor = ShadowDark)
                .clip(RoundedCornerShape(24.dp))
                .background(NeumoBg)
                .border(BorderStroke(1.5.dp, borderTheme.color), RoundedCornerShape(24.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(NeumoBg)
                    .border(BorderStroke(1.5.dp, borderTheme.color), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("👤", fontSize = 32.sp)
            }

            Text(
                text = profileName,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            ProfileDetailRow("USER ID", userIdText, AccentBlue, borderTheme.color)
            ProfileDetailRow("GEMIX NUMBER", gemixNumText, TextPrimary, borderTheme.color)
            ProfileDetailRow(
                "MASTER KEY",
                if (hasMasterKey) "••••••••" else "Not Set",
                TextPrimary,
                borderTheme.color
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(BorderStroke(1.dp, borderTheme.color), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GemixBorderTheme.entries.forEach { theme ->
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(theme.color)
                            .border(
                                width = if (theme == borderTheme) 2.5.dp else 1.5.dp,
                                color = if (theme == borderTheme) AccentBlue else Color.White,
                                shape = CircleShape
                            )
                            .clickable { onSelectTheme(theme) }
                    )
                }
            }
        }
    }
}

@Composable
fun ProfileDetailRow(label: String, value: String, valueColor: Color, borderColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NeumoBg)
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextMuted)
        Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
fun PlaceholderListScreen(
    title: String,
    icon: String,
    emptyTitle: String,
    emptySubtitle: String,
    borderColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 6.dp)
    ) {
        Text(
            text = title,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(NeumoBg)
                    .border(BorderStroke(1.5.dp, borderColor), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = icon, fontSize = 26.sp)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = emptyTitle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = emptySubtitle,
                fontSize = 12.sp,
                color = TextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun GemixBottomBar(
    currentTab: ScreenTab,
    borderColor: Color,
    onSelectTab: (ScreenTab) -> Unit
) {
    val items = listOf(
        Triple(ScreenTab.CALL, "📞", "Call"),
        Triple(ScreenTab.CHAT, "💬", "Chat"),
        Triple(ScreenTab.VIDEO, "🎥", "Video")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (tab, emoji, label) ->
            val selected = currentTab == tab
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSelectTab(tab) }
            ) {
                NeumoCircleButton(
                    text = emoji,
                    borderColor = borderColor,
                    isActive = selected,
                    size = 58,
                    fontSize = 22,
                    onClick = { onSelectTab(tab) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) AccentBlue else TextSecondary
                )
            }
        }
    }
}

@Composable
fun AddContactDialog(borderColor: Color, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var gemixId by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NeumoBg,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.border(BorderStroke(2.dp, borderColor), RoundedCornerShape(24.dp)),
        title = {
            Text("Add New Contact", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("NAME", fontSize = 11.sp) },
                    placeholder = { Text("Enter VIP Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
                OutlinedTextField(
                    value = gemixId,
                    onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) gemixId = it },
                    label = { Text("GEMIX NUMBER (5 DIGITS)", fontSize = 11.sp) },
                    placeholder = { Text("Enter 5-digit ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("NOTE", fontSize = 11.sp) },
                    placeholder = { Text("Add a private note...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Save Contact", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}