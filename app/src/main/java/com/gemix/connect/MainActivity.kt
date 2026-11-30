package com.gemix.connect

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// Exact WebView palette (#edf1f8, #c8ced8, #ffffff, #4285d4, #d4af37)
val WebBg = Color(0xFFEDF1F8)
val WebLockedBg = Color(0xFFE3E8F2)
val WebTextDark = Color(0xFF222835)
val WebTextSub = Color(0xFF555B68)
val WebTextMuted = Color(0xFF6C7382)
val WebBlue = Color(0xFF4285D4)
val WebShadowDark = Color(0xFFC8CED8)
val WebShadowLight = Color(0xFFFFFFFF)
val WebGold = Color(0xFFD4AF37)
val WebGoldActive = Color(0xFFFFD700)
val WebError = Color(0xFFFF4B5C)

private const val PREFS_NAME = "gemix_connect_prefs"
private const val KEY_PENDING_LOGIN = "gemix_pending_login"
private const val KEY_VIP_SESSION = "gemix_vip_session"
private const val FIRESTORE_BASE =
    "https://firestore.googleapis.com/v1/projects/gemix-communication/databases/(default)/documents"
private const val SHOP_BASE_URL = "https://gemix-shop.web.app/"

enum class BorderSwatchTheme(val color: Color, val label: String) {
    SKY(Color(0xFF38BDF8), "Sky Blue"),
    PINK(Color(0xFFF9A8D4), "Soft Pink"),
    RED(Color(0xFFEF4444), "Red"),
    BLACK(Color(0xFF090D16), "Black"),
    WHITE(Color(0xFFFFFFFF), "White"),
    PURPLE(Color(0xFFC084FC), "Soft Purple"),
    GOLD(WebGold, "Gold VIP")
}

enum class AppScreen {
    HOME, PROFILE, CALL, CHAT, VIDEO
}

data class LicenseCheckResult(
    val isActive: Boolean,
    val gemixNum: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GemixConnectWebUiApp()
        }
    }
}

private fun bitmapToSmallBase64(bitmap: Bitmap?, maxDim: Int = 220, quality: Int = 75): String {
    if (bitmap == null) return ""
    return runCatching {
        val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrDefault("")
}

private fun base64ToBitmap(b64: String?): Bitmap? {
    if (b64.isNullOrBlank()) return null
    return runCatching {
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

private fun firestoreStringField(fields: JSONObject, key: String): String {
    val fieldObj = fields.optJSONObject(key) ?: return ""
    return fieldObj.optString("stringValue", "").trim()
}

private suspend fun fetchLicenseForUserId(fullUserId: String): LicenseCheckResult? =
    withContext(Dispatchers.IO) {
        if (fullUserId.isBlank()) return@withContext null
        val urlStr = "$FIRESTORE_BASE/licenses/${URLEncoder.encode(fullUserId, "UTF-8")}"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
        }
        try {
            if (conn.responseCode !in 200..299) {
                return@withContext LicenseCheckResult(isActive = false, gemixNum = "")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val fields = json.optJSONObject("fields") ?: return@withContext LicenseCheckResult(false, "")
            val status = firestoreStringField(fields, "status").lowercase()
            val num = firestoreStringField(fields, "gemixNum")
            val active = status == "active" && Regex("^\\d{5}$").matches(num)
            LicenseCheckResult(isActive = active, gemixNum = if (active) num else "")
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

private suspend fun upsertUserProfileFirestore(
    gemixNum: String,
    name: String,
    userId: String,
    masterKey: String,
    avatarBase64: String
): Boolean = withContext(Dispatchers.IO) {
    val urlStr = "$FIRESTORE_BASE/users/${URLEncoder.encode(gemixNum, "UTF-8")}"
    val payload = JSONObject().apply {
        put("fields", JSONObject().apply {
            put("name", JSONObject().put("stringValue", name))
            put("gemixNum", JSONObject().put("stringValue", gemixNum))
            put("userId", JSONObject().put("stringValue", userId))
            put("masterKey", JSONObject().put("stringValue", masterKey))
            put("avatarBase64", JSONObject().put("stringValue", avatarBase64))
            put("online", JSONObject().put("booleanValue", true))
        })
    }
    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
        requestMethod = "PATCH"
        doOutput = true
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
    }
    try {
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        conn.responseCode in 200..299
    } catch (_: Exception) {
        false
    } finally {
        conn.disconnect()
    }
}

private suspend fun saveContactFirestore(
    ownerGemixNum: String,
    contactName: String,
    contactGemixId: String,
    note: String
): Boolean = withContext(Dispatchers.IO) {
    val urlStr =
        "$FIRESTORE_BASE/users/${URLEncoder.encode(ownerGemixNum, "UTF-8")}/contacts/${URLEncoder.encode(contactGemixId, "UTF-8")}"
    val payload = JSONObject().apply {
        put("fields", JSONObject().apply {
            put("name", JSONObject().put("stringValue", contactName))
            put("gemixId", JSONObject().put("stringValue", contactGemixId))
            put("note", JSONObject().put("stringValue", note))
            put("initial", JSONObject().put("stringValue", contactName.firstOrNull()?.uppercase() ?: "V"))
        })
    }
    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
        requestMethod = "PATCH"
        doOutput = true
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
    }
    try {
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        conn.responseCode in 200..299
    } catch (_: Exception) {
        false
    } finally {
        conn.disconnect()
    }
}

private fun openGemixShopInBrowser(context: Context, name: String, fullUserId: String) {
    val encodedName = URLEncoder.encode(name, "UTF-8")
    val encodedUserId = URLEncoder.encode(fullUserId, "UTF-8")
    val shopUri = Uri.parse("${SHOP_BASE_URL}?name=$encodedName&userId=$encodedUserId")
    val intent = Intent(Intent.ACTION_VIEW, shopUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

/**
 * Outer neomorphic shadow: 6px 6px 12px #c8ced8, -6px -6px 12px #ffffff + subtle border glow
 */
fun Modifier.webNeumoRaised(
    radius: Dp = 18.dp,
    offset: Dp = 6.dp,
    glow: Color = WebGold,
    circle: Boolean = false
): Modifier = composed {
    val density = LocalDensity.current
    val pxOff = with(density) { offset.toPx() }
    val pxRad = with(density) { radius.toPx() }

    this.drawBehind {
        if (circle) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = glow.copy(alpha = 0.16f),
                radius = r + pxOff * 0.4f,
                center = c
            )
            drawCircle(
                color = WebShadowDark.copy(alpha = 0.85f),
                radius = r,
                center = Offset(c.x + pxOff * 0.75f, c.y + pxOff * 0.75f)
            )
            drawCircle(
                color = WebShadowLight.copy(alpha = 0.96f),
                radius = r,
                center = Offset(c.x - pxOff * 0.75f, c.y - pxOff * 0.75f)
            )
        } else {
            drawRoundRect(
                color = glow.copy(alpha = 0.14f),
                topLeft = Offset(-pxOff * 0.35f, -pxOff * 0.35f),
                size = Size(size.width + pxOff * 0.7f, size.height + pxOff * 0.7f),
                cornerRadius = CornerRadius(pxRad + pxOff * 0.35f)
            )
            drawRoundRect(
                color = WebShadowDark.copy(alpha = 0.82f),
                topLeft = Offset(pxOff * 0.75f, pxOff * 0.75f),
                size = size,
                cornerRadius = CornerRadius(pxRad)
            )
            drawRoundRect(
                color = WebShadowLight.copy(alpha = 0.96f),
                topLeft = Offset(-pxOff * 0.75f, -pxOff * 0.75f),
                size = size,
                cornerRadius = CornerRadius(pxRad)
            )
        }
    }
}

/**
 * Inner inset shadow: inset 4px 4px 8px #c8ced8, inset -4px -4px 8px #ffffff
 */
fun Modifier.webNeumoInset(
    radius: Dp = 16.dp,
    depth: Dp = 4.dp,
    circle: Boolean = false
): Modifier = composed {
    val density = LocalDensity.current
    val pxD = with(density) { depth.toPx() }
    val pxR = with(density) { radius.toPx() }

    this.drawBehind {
        if (circle) {
            val r = (size.minDimension / 2f) - pxD * 0.4f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = WebShadowDark.copy(alpha = 0.65f),
                radius = r,
                center = Offset(c.x - pxD * 0.25f, c.y - pxD * 0.25f),
                style = Stroke(width = pxD * 0.7f, cap = StrokeCap.Round)
            )
            drawCircle(
                color = WebShadowLight.copy(alpha = 0.85f),
                radius = r,
                center = Offset(c.x + pxD * 0.25f, c.y + pxD * 0.25f),
                style = Stroke(width = pxD * 0.55f, cap = StrokeCap.Round)
            )
        } else {
            drawRoundRect(
                color = WebShadowDark.copy(alpha = 0.62f),
                topLeft = Offset(pxD * 0.2f, pxD * 0.2f),
                size = Size(size.width - pxD * 0.4f, size.height - pxD * 0.4f),
                cornerRadius = CornerRadius(pxR),
                style = Stroke(width = pxD * 0.65f)
            )
            drawRoundRect(
                color = WebShadowLight.copy(alpha = 0.85f),
                topLeft = Offset(pxD * 0.55f, pxD * 0.55f),
                size = Size(size.width - pxD * 0.4f, size.height - pxD * 0.4f),
                cornerRadius = CornerRadius(pxR),
                style = Stroke(width = pxD * 0.5f)
            )
        }
    }
}

@Composable
fun GemixConnectWebUiApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    var screen by remember { mutableStateOf(AppScreen.HOME) }
    var borderTheme by remember { mutableStateOf(BorderSwatchTheme.GOLD) }
    var showLoginModal by remember { mutableStateOf(true) }
    var showAddContact by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    var profileName by remember { mutableStateOf("YOUR INFO") }
    var userIdSuffix by remember { mutableStateOf("") }
    var gemixNum by remember { mutableStateOf("—") }
    var masterKey by remember { mutableStateOf("") }
    var avatarBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var resumeTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val savedSessionRaw = prefs.getString(KEY_VIP_SESSION, null)
        if (!savedSessionRaw.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(savedSessionRaw)
                profileName = obj.optString("name", "YOUR INFO")
                val fullId = obj.optString("userId", "")
                userIdSuffix = fullId.removePrefix("G_")
                gemixNum = obj.optString("gemixNum", "—")
                masterKey = obj.optString("masterKey", "")
                avatarBitmap = base64ToBitmap(obj.optString("avatarBase64", ""))
                showLoginModal = false
            }
        } else {
            val draftRaw = prefs.getString(KEY_PENDING_LOGIN, null)
            if (!draftRaw.isNullOrBlank()) {
                runCatching {
                    val obj = JSONObject(draftRaw)
                    profileName = obj.optString("name", "")
                    val fullId = obj.optString("userId", "")
                    userIdSuffix = fullId.removePrefix("G_")
                    masterKey = obj.optString("masterKey", "")
                    avatarBitmap = base64ToBitmap(obj.optString("avatarBase64", ""))
                }
            }
            showLoginModal = true
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            kotlinx.coroutines.delay(2200)
            toastMessage = null
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            runCatching {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()?.let { bmp ->
                avatarBitmap = bmp
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(WebBg),
        containerColor = WebBg,
        topBar = {
            WebTopBar(
                screen = screen,
                borderColor = borderTheme.color,
                onHome = { screen = AppScreen.HOME },
                onProfile = { screen = AppScreen.PROFILE },
                onAdd = { showAddContact = true }
            )
        },
        bottomBar = {
            WebBottomBar(
                screen = screen,
                borderColor = borderTheme.color,
                onSelect = { screen = it }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            when (screen) {
                AppScreen.HOME -> WebHomeScreen()
                AppScreen.PROFILE -> WebProfileScreen(
                    name = profileName,
                    userId = if (userIdSuffix.isBlank()) "—" else "G_$userIdSuffix",
                    gemixNum = gemixNum,
                    masterKeyMasked = if (masterKey.isBlank()) "••••••••" else "•".repeat(masterKey.length),
                    avatar = avatarBitmap,
                    theme = borderTheme,
                    onEditLogin = { showLoginModal = true },
                    onSelectTheme = { borderTheme = it },
                    onRingtoneClick = { toastMessage = "Ringtone Settings ready" }
                )
                AppScreen.CALL -> WebEmptyScreen(
                    title = "Calls",
                    icon = "📞",
                    heading = "No Contacts Yet",
                    sub = "Tap + at the top right to add a VIP contact",
                    borderColor = borderTheme.color
                )
                AppScreen.CHAT -> WebEmptyScreen(
                    title = "Chats",
                    icon = "💬",
                    heading = "No Chats Yet",
                    sub = "Add a contact using + to start messaging",
                    borderColor = borderTheme.color
                )
                AppScreen.VIDEO -> WebEmptyScreen(
                    title = "Video Call",
                    icon = "🎥",
                    heading = "No Video Contacts",
                    sub = "Add contacts via + to start a private PiP video call",
                    borderColor = borderTheme.color
                )
            }

            if (toastMessage != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(WebTextDark)
                        .border(BorderStroke(1.5.dp, WebGold), RoundedCornerShape(20.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = toastMessage.orEmpty(),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (showLoginModal) {
            WebUserLoginModal(
                borderColor = borderTheme.color,
                initialName = if (profileName == "YOUR INFO") "" else profileName,
                initialSuffix = userIdSuffix,
                initialKey = masterKey,
                initialGemixNum = if (Regex("^\\d{5}$").matches(gemixNum)) gemixNum else "",
                avatar = avatarBitmap,
                resumeTrigger = resumeTrigger,
                onPickAvatar = { avatarPicker.launch("image/*") },
                onShopClick = { n, s, k, onDone ->
                    val cleanName = n.trim()
                    val cleanSuffix = s.trim()
                    val cleanKey = k.trim()
                    if (cleanName.isBlank() || cleanSuffix.isBlank() || cleanKey.isBlank()) {
                        onDone("Fill Name, User ID & Master Key first before opening the Shop!")
                    } else {
                        val fullUserId = "G_$cleanSuffix"
                        val draftJson = JSONObject().apply {
                            put("name", cleanName)
                            put("userId", fullUserId)
                            put("masterKey", cleanKey)
                            put("avatarBase64", bitmapToSmallBase64(avatarBitmap))
                        }
                        prefs.edit().putString(KEY_PENDING_LOGIN, draftJson.toString()).apply()
                        openGemixShopInBrowser(context, cleanName, fullUserId)
                        onDone(null)
                    }
                },
                onEnterConnect = { n, s, k, activeNum, onResult ->
                    val fullUserId = "G_$s"
                    scope.launch {
                        val lic = fetchLicenseForUserId(fullUserId)
                        val verifiedNum = if (lic != null && lic.isActive) lic.gemixNum else activeNum
                        if (!Regex("^\\d{5}$").matches(verifiedNum)) {
                            onResult(false, "Number not active for this User ID! Complete activation in Shop.")
                            return@launch
                        }
                        val b64Avatar = bitmapToSmallBase64(avatarBitmap)
                        upsertUserProfileFirestore(verifiedNum, n, fullUserId, k, b64Avatar)
                        val sessionJson = JSONObject().apply {
                            put("name", n)
                            put("gemixNum", verifiedNum)
                            put("userId", fullUserId)
                            put("masterKey", k)
                            put("avatarBase64", b64Avatar)
                        }
                        prefs.edit()
                            .putString(KEY_VIP_SESSION, sessionJson.toString())
                            .remove(KEY_PENDING_LOGIN)
                            .apply()

                        profileName = n
                        userIdSuffix = s
                        gemixNum = verifiedNum
                        masterKey = k
                        showLoginModal = false
                        toastMessage = "Welcome to Gemix Connect ($verifiedNum)!"
                        onResult(true, null)
                    }
                },
                onRestoreKey = { k, onResult ->
                    scope.launch {
                        val savedSessionRaw = prefs.getString(KEY_VIP_SESSION, null)
                        if (!savedSessionRaw.isNullOrBlank()) {
                            val obj = JSONObject(savedSessionRaw)
                            if (obj.optString("masterKey", "") == k) {
                                profileName = obj.optString("name", "VIP USER")
                                userIdSuffix = obj.optString("userId", "").removePrefix("G_")
                                gemixNum = obj.optString("gemixNum", "—")
                                masterKey = k
                                avatarBitmap = base64ToBitmap(obj.optString("avatarBase64", ""))
                                showLoginModal = false
                                toastMessage = "Session Restored!"
                                onResult(true, null)
                                return@launch
                            }
                        }
                        onResult(false, "Master Key backup not found on this device.")
                    }
                }
            )
        }

        if (showAddContact) {
            WebAddContactModal(
                borderColor = borderTheme.color,
                ownerGemixNum = gemixNum,
                onDismiss = { showAddContact = false },
                onSaved = { savedName ->
                    showAddContact = false
                    toastMessage = "$savedName added!"
                }
            )
        }
    }
}

@Composable
fun WebNeumoRoundBtn(
    symbol: String,
    borderColor: Color,
    active: Boolean = false,
    size: Int = 46,
    fontSize: Int = 20,
    onClick: () -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sunken = active || pressed
    val strokeColor = if (sunken) WebGoldActive else borderColor

    Box(
        modifier = Modifier
            .size(size.dp)
            .then(
                if (!sunken) {
                    Modifier.webNeumoRaised(
                        radius = (size / 2).dp,
                        offset = 6.dp,
                        glow = borderColor,
                        circle = true
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .background(WebBg)
            .then(
                if (sunken) {
                    Modifier.webNeumoInset(
                        radius = (size / 2).dp,
                        depth = 4.dp,
                        circle = true
                    )
                } else {
                    Modifier
                }
            )
            .border(BorderStroke(1.5.dp, strokeColor), CircleShape)
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            fontSize = fontSize.sp,
            color = if (sunken) WebBlue else WebTextDark
        )
    }
}

@Composable
fun WebTopBar(
    screen: AppScreen,
    borderColor: Color,
    onHome: () -> Unit,
    onProfile: () -> Unit,
    onAdd: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        WebNeumoRoundBtn(
            symbol = "🏠",
            borderColor = borderColor,
            active = screen == AppScreen.HOME,
            onClick = onHome
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WebNeumoRoundBtn(
                symbol = "👤",
                borderColor = borderColor,
                active = screen == AppScreen.PROFILE,
                onClick = onProfile
            )
            WebNeumoRoundBtn(
                symbol = "+",
                borderColor = borderColor,
                fontSize = 22,
                onClick = onAdd
            )
        }
    }
}

@Composable
fun WebHomeScreen() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(84.dp)) {
            val w = size.width
            val h = size.height

            drawPath(
                Path().apply {
                    moveTo(w * 0.50f, h * 0.08f)
                    lineTo(w * 0.88f, h * 0.35f)
                    lineTo(w * 0.50f, h * 0.92f)
                    lineTo(w * 0.12f, h * 0.35f)
                    close()
                },
                color = Color(0xFF73B8FF)
            )
            drawPath(
                Path().apply {
                    moveTo(w * 0.50f, h * 0.08f)
                    lineTo(w * 0.50f, h * 0.92f)
                    lineTo(w * 0.12f, h * 0.35f)
                    close()
                },
                color = WebBlue
            )
            drawPath(
                Path().apply {
                    moveTo(w * 0.50f, h * 0.08f)
                    lineTo(w * 0.88f, h * 0.35f)
                    lineTo(w * 0.50f, h * 0.50f)
                    close()
                },
                color = Color(0xFFB6E0FF)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "GEMIX CONNECT",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = WebTextDark,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "made for\nVIP'S",
            fontSize = 15.sp,
            lineHeight = 22.5.sp,
            color = WebTextSub,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun WebProfileScreen(
    name: String,
    userId: String,
    gemixNum: String,
    masterKeyMasked: String,
    avatar: Bitmap?,
    theme: BorderSwatchTheme,
    onEditLogin: () -> Unit,
    onSelectTheme: (BorderSwatchTheme) -> Unit,
    onRingtoneClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "My Profile",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = WebTextDark
            )
            Box(
                modifier = Modifier
                    .webNeumoRaised(radius = 20.dp, offset = 4.dp, glow = theme.color)
                    .clip(RoundedCornerShape(20.dp))
                    .background(WebBg)
                    .border(BorderStroke(1.5.dp, theme.color), RoundedCornerShape(20.dp))
                    .clickable { onEditLogin() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "EDIT LOGIN",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WebBlue
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .webNeumoRaised(radius = 24.dp, offset = 8.dp, glow = theme.color)
                .clip(RoundedCornerShape(24.dp))
                .background(WebBg)
                .border(BorderStroke(1.5.dp, theme.color), RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(WebBg)
                    .webNeumoInset(radius = 42.dp, depth = 5.dp, circle = true)
                    .border(BorderStroke(1.5.dp, theme.color), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (avatar != null) {
                    Image(
                        bitmap = avatar.asImageBitmap(),
                        contentDescription = "Avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(text = "👤", fontSize = 32.sp, color = WebBlue)
                }
            }

            Text(
                text = name,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = WebTextDark
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(WebBg)
                    .webNeumoInset(radius = 14.dp, depth = 3.dp)
                    .border(BorderStroke(1.dp, theme.color), RoundedCornerShape(14.dp))
                    .clickable { onRingtoneClick() }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "🔔 Ringtone Settings",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WebBlue
                )
            }

            WebDetailRow("USER ID", userId, WebBlue, theme.color)
            WebDetailRow("GEMIX NUMBER", gemixNum, WebTextDark, theme.color)
            WebDetailRow("MASTER KEY", masterKeyMasked, WebTextDark, theme.color)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(WebBg)
                    .webNeumoInset(radius = 14.dp, depth = 3.dp)
                    .border(BorderStroke(1.5.dp, theme.color), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BorderSwatchTheme.entries.forEach { swatch ->
                    val selected = swatch == theme
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(swatch.color)
                            .border(
                                width = if (selected) 2.5.dp else 1.5.dp,
                                color = if (selected) WebBlue else Color.White,
                                shape = CircleShape
                            )
                            .clickable { onSelectTheme(swatch) }
                    )
                }
            }
        }
    }
}

@Composable
fun WebDetailRow(label: String, value: String, valueColor: Color, borderColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WebBg)
            .webNeumoInset(radius = 14.dp, depth = 3.dp)
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WebTextMuted)
        Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
fun WebEmptyScreen(
    title: String,
    icon: String,
    heading: String,
    sub: String,
    borderColor: Color
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = title,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = WebTextDark,
            modifier = Modifier.padding(start = 4.dp, bottom = 12.dp)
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
                    .background(WebBg)
                    .webNeumoInset(radius = 32.dp, depth = 4.dp, circle = true)
                    .border(BorderStroke(1.5.dp, borderColor), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = icon, fontSize = 26.sp, color = WebBlue)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = heading, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = WebTextDark)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = sub, fontSize = 12.sp, color = WebTextMuted, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun WebBottomBar(
    screen: AppScreen,
    borderColor: Color,
    onSelect: (AppScreen) -> Unit
) {
    val tabs = listOf(
        Triple(AppScreen.CALL, "📞", "Call"),
        Triple(AppScreen.CHAT, "💬", "Chat"),
        Triple(AppScreen.VIDEO, "🎥", "Video")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { (target, emoji, label) ->
            val active = screen == target
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSelect(target) }
            ) {
                WebNeumoRoundBtn(
                    symbol = emoji,
                    borderColor = borderColor,
                    active = active,
                    size = 58,
                    fontSize = 22,
                    onClick = { onSelect(target) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (active) WebBlue else WebTextSub
                )
            }
        }
    }
}

@Composable
fun WebUserLoginModal(
    borderColor: Color,
    initialName: String,
    initialSuffix: String,
    initialKey: String,
    initialGemixNum: String,
    avatar: Bitmap?,
    resumeTrigger: Int,
    onPickAvatar: () -> Unit,
    onShopClick: (name: String, suffix: String, key: String, onDone: (String?) -> Unit) -> Unit,
    onEnterConnect: (name: String, suffix: String, key: String, activeNum: String, onResult: (Boolean, String?) -> Unit) -> Unit,
    onRestoreKey: (key: String, onResult: (Boolean, String?) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var suffix by remember { mutableStateOf(initialSuffix) }
    var masterKey by remember { mutableStateOf(initialKey) }
    var gemixNum by remember { mutableStateOf(initialGemixNum) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    LaunchedEffect(suffix, resumeTrigger) {
        val cleanSuffix = suffix.trim()
        if (cleanSuffix.isBlank()) {
            gemixNum = ""
            return@LaunchedEffect
        }
        val fullId = "G_$cleanSuffix"
        val res = fetchLicenseForUserId(fullId)
        if (res != null && res.isActive && suffix.trim() == cleanSuffix) {
            gemixNum = res.gemixNum
            errorText = null
        } else if (suffix.trim() == cleanSuffix) {
            gemixNum = ""
        }
    }

    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 690.dp)
                .webNeumoRaised(radius = 24.dp, offset = 10.dp, glow = borderColor)
                .clip(RoundedCornerShape(24.dp))
                .background(WebBg)
                .border(BorderStroke(2.dp, borderColor), RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "💎 USER LOGIN",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = WebTextDark
                )
                WebNeumoRoundBtn(
                    symbol = "🛒",
                    borderColor = borderColor,
                    size = 40,
                    fontSize = 18,
                    onClick = {
                        onShopClick(name, suffix, masterKey) { err ->
                            errorText = err
                        }
                    }
                )
            }

            Text(
                text = "PROFILE PICTURE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = WebTextSub,
                modifier = Modifier.padding(start = 6.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(WebBg)
                    .webNeumoInset(radius = 18.dp, depth = 3.dp)
                    .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(18.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .webNeumoRaised(radius = 26.dp, offset = 4.dp, glow = borderColor, circle = true)
                        .clip(CircleShape)
                        .background(WebBg)
                        .border(BorderStroke(1.5.dp, borderColor), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatar != null) {
                        Image(
                            bitmap = avatar.asImageBitmap(),
                            contentDescription = "Avatar Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(text = "👤", fontSize = 20.sp, color = WebBlue)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .webNeumoRaised(radius = 20.dp, offset = 4.dp, glow = borderColor)
                            .clip(RoundedCornerShape(20.dp))
                            .background(WebBg)
                            .border(BorderStroke(1.5.dp, borderColor), RoundedCornerShape(20.dp))
                            .clickable { onPickAvatar() }
                            .padding(vertical = 8.dp, horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Select from Device",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WebBlue
                        )
                    }
                    Text(
                        text = "Upload local image for avatar",
                        fontSize = 10.sp,
                        color = WebTextMuted
                    )
                }
            }

            Text(
                text = "NAME",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = WebTextSub,
                modifier = Modifier.padding(start = 6.dp)
            )
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorText = null
                },
                placeholder = { Text("Enter your VIP Name", fontSize = 14.sp, color = WebTextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = WebBg,
                    unfocusedContainerColor = WebBg,
                    focusedTextColor = WebTextDark,
                    unfocusedTextColor = WebTextDark,
                    focusedBorderColor = borderColor,
                    unfocusedBorderColor = borderColor.copy(alpha = 0.65f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .webNeumoInset(radius = 16.dp, depth = 4.dp)
            )

            Text(
                text = "USER ID (STARTS WITH G_)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = WebTextSub,
                modifier = Modifier.padding(start = 6.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(WebBg)
                    .webNeumoInset(radius = 16.dp, depth = 4.dp)
                    .border(BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "G_",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WebBlue
                )
                TextField(
                    value = suffix,
                    onValueChange = {
                        suffix = it
                        errorText = null
                    },
                    placeholder = { Text("letters, numbers, special chars...", fontSize = 14.sp, color = WebTextMuted) },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedTextColor = WebTextDark,
                        unfocusedTextColor = WebTextDark,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "MASTER KEY",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = WebTextSub,
                modifier = Modifier.padding(start = 6.dp)
            )
            OutlinedTextField(
                value = masterKey,
                onValueChange = {
                    masterKey = it
                    errorText = null
                },
                placeholder = { Text("Enter your secret Master Key", fontSize = 14.sp, color = WebTextMuted) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = WebBg,
                    unfocusedContainerColor = WebBg,
                    focusedTextColor = WebTextDark,
                    unfocusedTextColor = WebTextDark,
                    focusedBorderColor = borderColor,
                    unfocusedBorderColor = borderColor.copy(alpha = 0.65f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .webNeumoInset(radius = 16.dp, depth = 4.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("GEMIX NUMBER (5 DIGITS)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WebTextSub)
                Text(
                    text = if (Regex("^\\d{5}$").matches(gemixNum)) "✅ ACTIVATED" else "🔒 LOCKED • BUY VIA 🛒",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = WebBlue
                )
            }
            OutlinedTextField(
                value = gemixNum,
                onValueChange = { },
                readOnly = true,
                enabled = false,
                placeholder = { Text("Auto-fills after Shop Activation", fontSize = 14.sp, color = WebTextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    disabledContainerColor = WebLockedBg,
                    disabledTextColor = WebBlue,
                    disabledBorderColor = borderColor.copy(alpha = 0.55f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorText != null) {
                Text(
                    text = errorText.orEmpty(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WebError,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }

            Button(
                enabled = !isVerifying,
                onClick = {
                    val cleanName = name.trim()
                    val cleanSuffix = suffix.trim()
                    val cleanKey = masterKey.trim()
                    if (cleanName.isBlank() || cleanSuffix.isBlank() || cleanKey.isBlank()) {
                        errorText = "Please fill Name, User ID & Master Key!"
                        return@Button
                    }
                    if (!Regex("^\\d{5}$").matches(gemixNum)) {
                        errorText = "Gemix Number is locked! Tap the cart icon to buy & activate your 5-digit number."
                        return@Button
                    }
                    isVerifying = true
                    errorText = null
                    onEnterConnect(cleanName, cleanSuffix, cleanKey, gemixNum) { ok, err ->
                        isVerifying = false
                        if (!ok) errorText = err ?: "Verification failed"
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = WebBlue, contentColor = Color.White),
                border = BorderStroke(1.5.dp, WebGoldActive),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .webNeumoRaised(radius = 16.dp, offset = 5.dp, glow = WebGoldActive)
            ) {
                Text(
                    text = if (isVerifying) "Verifying License..." else "Enter Gemix Connect",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            Button(
                enabled = !isVerifying,
                onClick = {
                    if (masterKey.isBlank()) {
                        errorText = "Enter your Master Key to restore login!"
                    } else {
                        errorText = null
                        onRestoreKey(masterKey.trim()) { ok, err ->
                            if (!ok) errorText = err ?: "Restore failed"
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = WebBg, contentColor = WebBlue),
                border = BorderStroke(1.5.dp, borderColor),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .webNeumoRaised(radius = 16.dp, offset = 4.dp, glow = borderColor)
            ) {
                Text(
                    text = "🔑  use Master Key to login",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun WebAddContactModal(
    borderColor: Color,
    ownerGemixNum: String,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var id by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WebBg,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .webNeumoRaised(radius = 24.dp, offset = 8.dp, glow = borderColor)
            .border(BorderStroke(2.dp, borderColor), RoundedCornerShape(24.dp)),
        title = {
            Text("Add New Contact", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = WebTextDark)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorText = null
                    },
                    label = { Text("NAME", fontSize = 11.sp) },
                    placeholder = { Text("Enter VIP Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
                OutlinedTextField(
                    value = id,
                    onValueChange = {
                        if (it.length <= 5 && it.all(Char::isDigit)) {
                            id = it
                            errorText = null
                        }
                    },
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
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WebError
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = {
                    val cleanName = name.trim()
                    val cleanId = id.trim()
                    if (cleanName.isBlank() || cleanId.length != 5) {
                        errorText = if (cleanName.isBlank()) "Please enter a VIP Name!" else "Gemix Number must be exact 5 digits!"
                        return@Button
                    }
                    if (!Regex("^\\d{5}$").matches(ownerGemixNum)) {
                        errorText = "Complete login with an active 5-digit Gemix Number first!"
                        return@Button
                    }
                    saving = true
                    scope.launch {
                        val ok = saveContactFirestore(ownerGemixNum, cleanName, cleanId, note.trim())
                        saving = false
                        if (ok) {
                            onSaved(cleanName)
                        } else {
                            errorText = "Cloud sync failed! Check network."
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = WebBlue, contentColor = Color.White),
                border = BorderStroke(1.5.dp, WebGoldActive),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(if (saving) "Saving..." else "Save Contact", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = WebTextSub)
            }
        }
    )
}