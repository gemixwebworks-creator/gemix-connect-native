// ============================================================
// GEMIX CONNECT - NATIVE RESTART - FILE 3 / 11
// Path: app/src/main/java/com/gemix/connect/utils/NeuModifiers.kt
// Source: nee anupina NEW style.css - exact shadow values
// ============================================================
// Ithu mattum paste pannu. File 1, 2 ah thodathe.
// Adutha file: data/model/Models.kt
// ============================================================
// MUKKIYAM: Compose la shadow order thappu panna
// Web la maari double-shadow varathu. Itha maari thaan
// pannanum: background -> border -> shadow
// Material Button / Card use panna koodathu - athula
// oru shadow thaan varum, namakku 2 shadow venum.
// ============================================================
package com.gemix.connect.utils

import com.gemix.connect.ui.theme.*

import com.gemix.connect.ui.theme.*

import com.gemix.connect.ui.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// --- Raised (veliya thookuna) Neumorphic ---
// CSS: .nav-btn
// box-shadow: 6px 6px 12px #c8ced8, -6px -6px 12px #ffffff
// Compose la 2 shadow direct ah mudiyathu -
// oru shadow + oru light offset Box / border combo va use pannurom.
// Ithu thaan Web ku closest native match.
fun Modifier.neuRaised(
    shape: Shape = RoundedCornerShape(16.dp),
    bg: Color = GemixColors.Background,
    borderColor: Color = GemixColors.BorderWhite,
    borderWidth: Dp = 1.5.dp,
    elevation: Dp = 6.dp
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        ambientColor = GemixColors.ShadowDark,
        spotColor = GemixColors.ShadowDark
    )
    .background(color = bg, shape = shape)
    .border(width = borderWidth, color = borderColor, shape = shape)

// --- Inset (ulla kuzhinja) Neumorphic ---
// CSS: .neumo-input
// box-shadow: inset 4px 4px 8px #c8ced8, inset -4px -4px 8px #ffffff
// Compose la inset shadow direct ah illa -
// athunala inner border + dark bg tint va use pannurom.
// Input / Prefix field ku ithu thaan.
fun Modifier.neuInset(
    shape: Shape = RoundedCornerShape(16.dp),
    bg: Color = GemixColors.Background,
    borderColor: Color = GemixColors.BorderWhite,
    borderWidth: Dp = 1.dp
): Modifier = this
    .background(color = bg, shape = shape)
    .border(width = borderWidth, color = borderColor, shape = shape)

// --- Circle Raised - Top bar / Cart / Close button ---
// CSS: .nav-btn - 46px circle
// CSS: .cart-badge-icon - 40px circle
// CSS: .close-modal - 34px circle
fun Modifier.neuCircle(
    bg: Color = GemixColors.Background,
    borderColor: Color = GemixColors.BorderWhite,
    borderWidth: Dp = 1.5.dp,
    elevation: Dp = 6.dp
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = CircleShape,
        ambientColor = GemixColors.ShadowDark,
        spotColor = GemixColors.ShadowDark
    )
    .background(color = bg, shape = CircleShape)
    .border(width = borderWidth, color = borderColor, shape = CircleShape)

// --- Modal / Card Raised ---
// CSS: .modal-box
// background #edf1f8, radius 24px, border 2px #ffffff
// box-shadow: 10px 10px 25px rgba(0,0,0,0.22), -6px -6px 16px rgba(255,255,255,0.7)
fun Modifier.neuModal(
    bg: Color = GemixColors.Background,
    borderColor: Color = GemixColors.BorderWhite
): Modifier = this
    .shadow(
        elevation = 10.dp,
        shape = RoundedCornerShape(24.dp),
        ambientColor = Color(0x38000000),
        spotColor = Color(0x38000000)
    )
    .background(color = bg, shape = RoundedCornerShape(24.dp))
    .border(width = 2.dp, color = borderColor, shape = RoundedCornerShape(24.dp))

// --- Blue Primary Button ---
// CSS: .save-contact-btn
// background #4285d4, radius 16px, border 1.5px #ffffff
// box-shadow: 5px 5px 12px #b8c6db
fun Modifier.neuBlueButton(
    bg: Color = GemixColors.Blue
): Modifier = this
    .shadow(
        elevation = 5.dp,
        shape = RoundedCornerShape(16.dp),
        ambientColor = GemixColors.ShadowBlueGrey,
        spotColor = GemixColors.ShadowBlueGrey
    )
    .background(color = bg, shape = RoundedCornerShape(16.dp))
    .border(width = 1.5.dp, color = GemixColors.BorderWhite, shape = RoundedCornerShape(16.dp))

// --- Locked Field ---
// CSS: .neumo-input.locked-field
// background #e3e8f2, color #4285d4
// Ithu click panna mudiyathu - readOnly thaan
fun Modifier.neuLockedField(
    bg: Color = GemixColors.LockedBg
): Modifier = this
    .background(color = bg, shape = RoundedCornerShape(16.dp))
    .border(width = 1.dp, color = GemixColors.BorderWhite, shape = RoundedCornerShape(16.dp))

fun Modifier.neuPressed(
    shape: Shape = RoundedCornerShape(16.dp),
    bg: Color = GemixColors.Background
): Modifier = this.neuInset(shape = shape, bg = bg)

fun Modifier.neuCard(
    shape: Shape = RoundedCornerShape(16.dp),
    bg: Color = GemixColors.Background
): Modifier = this.neuRaised(shape = shape, bg = bg, elevation = 4.dp)
