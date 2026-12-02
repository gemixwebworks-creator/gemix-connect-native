// ============================================================
// GEMIX CONNECT - NATIVE RESTART - FILE 2 / 11
// Path: app/src/main/java/com/gemix/connect/ui/theme/Theme.kt
// Source: nee anupina NEW style.css - 40,423 chars
// File 1 MainActivity.kt ku adutha file - ithu mattum paste pannu
// ============================================================
// MUKKIYAM: Pazhaya Gold #d4af37 ILLA.
// NEW CSS la border WHITE #ffffff thaan.
// ============================================================
package com.gemix.connect.ui.theme

import androidx.compose.ui.graphics.Color

object GemixColors {
    // Background - body / html - style.css
    val Background = Color(0xFFEDF1F8)

    // Border - NEW CSS :root --gold-border: 1.5px solid #ffffff
    val BorderWhite = Color(0xFFFFFFFF)
    val BorderWidth = 1.5f // dp la 1.5.dp a use pannu

    // Glow - NEW CSS :root --gold-glow: 0 0 8px rgba(255,255,255,0.35)
    val BorderGlow = Color(0x59FFFFFF) // 0.35 alpha white

    // Neumorphic shadows - .nav-btn / .modal-box / .neumo-input
    val ShadowDark = Color(0xFFC8CED8)  // 6px 6px 12px #c8ced8
    val ShadowLight = Color(0xFFFFFFFF) // -6px -6px 12px #ffffff
    val ShadowBlueGrey = Color(0xFFB8C6DB) // .save-contact-btn - 5px 5px 12px #b8c6db

    // Text
    val TextDark = Color(0xFF222835)  // heading / nav-btn color
    val TextGrey = Color(0xFF555B68)  // subtext / close-modal
    val TextHint = Color(0xFF6C7382)  // "Upload local image" hint

    // Primary Blue - .nav-btn.active / .save-contact-btn / locked field
    val Blue = Color(0xFF4285D4)
    val BlueActive = Color(0xFF4285D4)

    // Gold - active border mattum - .nav-btn.active { border-color: #ffd700 }
    // NOTE: normal border WHITE, active aana mattum GOLD
    val GoldActive = Color(0xFFFFD700)
    val GoldOld = Color(0xFFD4AF37) // pazhaya CSS - ippo use panna koodathu, reference ku mattum

    // Locked Gemix Number field - .neumo-input.locked-field
    val LockedBg = Color(0xFFE3E8F2)
    val LockedText = Color(0xFF4285D4) // blue, font 800, letter-spacing 2px

    // Error - .error-msg
    val ErrorRed = Color(0xFFFF4B5C)

    // Toast - .toast-pill
    val ToastBg = Color(0xFF222835)
    val ToastText = Color(0xFFFFFFFF)

    // Tick colours - .gemix-msg-tick - OLD WebView colours
    // Native la itha maathuvom - File 4 Chat la:
    // Sent = RED, Delivered = ORANGE, Read = GREEN
    // Ippo reference ku mattum Web colours:
    val TickSentWeb = Color(0xB8E2E8F0) // rgba(226,232,240,0.72)
    val TickDeliveredWeb = Color(0xEBF8FAFC) // rgba(248,250,252,0.92)
    val TickReadWeb = Color(0xFF38BDF8) // #38bdf8 - Web blue

    // Native Tick - UN MODIFICATION (Gemix rule)
    val TickSent = Color(0xFFEF4444)     // Single tick RED
    val TickDelivered = Color(0xFFFF7A00) // Double tick ORANGE
    val TickRead = Color(0xFF22C55E)      // Double tick GREEN (blue illa)

    // Border themes - setGemixBorderTheme() la irunthu
    // .gemix-border colours in CSS - profile border ku
    val BorderBlue = Color(0xFF38BDF8)
    val BorderPink = Color(0xFFF9A8D4)
    val BorderRed = Color(0xFFEF4444)
    val BorderBlack = Color(0xFF090D16)
    val BorderPurple = Color(0xFFC084FC)
}

object GemixDimens {
    // .nav-btn - 46px
    val NavBtnSize = 46
    // .cart-badge-icon - 40px
    val CartBtnSize = 40
    // .close-modal - 34px
    val CloseBtnSize = 34
    // .modal-box - radius 24px, padding 24px
    val ModalRadius = 24
    val ModalPadding = 24
    // .neumo-input - radius 16px, padding 13px 16px
    val InputRadius = 16
    // .save-contact-btn - radius 16px, padding 14px
    val PrimaryBtnRadius = 16
}

// Neumorphic shadow values - Compose la drawBehind / shadow use pannum pothu
// CSS: box-shadow: 6px 6px 12px #c8ced8, -6px -6px 12px #ffffff
// Raised:  dark bottom-right + light top-left
// Inset (pressed): inset 4px 4px 8px #c8ced8, inset -4px -4px 8px #ffffff
object GemixShadows {
    const val RaisedOffset = 6f
    const val RaisedBlur = 12f
    const val InsetOffset = 4f
    const val InsetBlur = 8f
    const val ModalOffset = 10f
    const val ModalBlur = 25f
}
