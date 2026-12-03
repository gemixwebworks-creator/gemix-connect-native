package com.gemix.connect.ui.call

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.gemix.connect.ui.theme.GemixColors
import com.gemix.connect.utils.neuBlueButton
import com.gemix.connect.utils.neuCard
import com.gemix.connect.utils.neuCircle
import com.gemix.connect.utils.neuPressed
import org.webrtc.SurfaceViewRenderer

@Composable
fun CallScreen(
    vm: CallViewModel,
    onAcceptIncoming: () -> Unit,
    onDeclineIncoming: () -> Unit,
    onEndCall: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by vm.ui.collectAsState()
    val isActiveCall = state.state == CallState.CHECKING ||
        state.state == CallState.RINGING ||
        state.state == CallState.CONNECTING ||
        state.state == CallState.CONNECTED ||
        state.state == CallState.OFFLINE
    val isIncoming = state.showIncomingBanner

    if (!isActiveCall && !isIncoming) return

    val displayName = when {
        isIncoming -> state.incomingCallerName.ifEmpty { "Incoming Call" }
        state.peerName.isNotEmpty() -> state.peerName
        state.peerGemixNum.isNotEmpty() -> "Gemix ${state.peerGemixNum}"
        else -> "Gemix Call"
    }

    val isVideo = if (isIncoming) state.incomingIsVideo else state.callType == CallType.VIDEO
    val statusLine = when {
        isIncoming -> if (isVideo) "INCOMING VIDEO CALL" else "INCOMING VOICE CALL"
        state.statusText.isNotEmpty() -> state.statusText
        else -> state.state.name
    }

    DisposableEffect(isVideo) {
        onDispose {
            vm.bindRemoteRenderer(null)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GemixColors.Background.copy(alpha = 0.98f))
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .neuCircle()
                        .clickable { onMinimize() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("⌄", fontSize = 20.sp, color = GemixColors.TextDark, fontWeight = FontWeight.Bold)
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .neuPressed()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isVideo) "VIP VIDEO" else "VIP VOICE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GemixColors.Blue
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .neuCard(shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = displayName.firstOrNull()?.uppercase() ?: "G",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = GemixColors.Blue
                    )
                }

                Text(
                    text = displayName,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = GemixColors.TextDark
                )

                if (state.peerGemixNum.isNotEmpty()) {
                    Text(
                        text = "#${state.peerGemixNum}",
                        fontSize = 13.sp,
                        color = GemixColors.TextGrey
                    )
                }

                Text(
                    text = statusLine,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (state.state == CallState.OFFLINE) GemixColors.ErrorRed else GemixColors.Blue
                )

                if (state.state == CallState.CONNECTING || state.state == CallState.CONNECTED) {
                    Text(
                        text = vm.formattedTimer(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = GemixColors.TextDark
                    )
                }

                if (isVideo) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .neuPressed()
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                SurfaceViewRenderer(ctx).also { renderer ->
                                    vm.bindRemoteRenderer(renderer)
                                }
                            },
                            update = { renderer ->
                                vm.bindRemoteRenderer(renderer)
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        if (!state.remoteVideoActive) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(GemixColors.Background.copy(alpha = 0.85f))
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (state.isCameraOn) {
                                        if (state.useFrontCamera) "Front Camera Ready • Waiting for Peer Video"
                                        else "Rear Camera Ready • Waiting for Peer Video"
                                    } else {
                                        "Camera Off"
                                    },
                                    fontSize = 13.sp,
                                    color = GemixColors.TextGrey
                                )
                            }
                        }
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isIncoming) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(GemixColors.ErrorRed)
                                    .clickable { onDeclineIncoming() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✕", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("Decline", fontSize = 12.sp, color = GemixColors.TextDark)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(GemixColors.TickRead)
                                    .clickable { onAcceptIncoming() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✓", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("Accept", fontSize = 12.sp, color = GemixColors.TextDark)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallActionCircle(
                            label = if (state.isMuted) "Unmute" else "Mute",
                            symbol = if (state.isMuted) "🔇" else "🎙",
                            active = state.isMuted,
                            onClick = vm::toggleMute
                        )
                        CallActionCircle(
                            label = if (state.isSpeakerOn) "Earpiece" else "Speaker",
                            symbol = if (state.isSpeakerOn) "🔊" else "🔈",
                            active = state.isSpeakerOn,
                            onClick = onToggleSpeaker
                        )
                        if (isVideo) {
                            CallActionCircle(
                                label = if (state.isCameraOn) "Cam Off" else "Cam On",
                                symbol = "📷",
                                active = !state.isCameraOn,
                                onClick = vm::toggleCamera
                            )
                            CallActionCircle(
                                label = "Flip",
                                symbol = "🔄",
                                active = false,
                                onClick = vm::switchCamera
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(GemixColors.ErrorRed)
                            .clickable { onEndCall() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "End Call",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallActionCircle(
    label: String,
    symbol: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .then(
                    if (active) Modifier.neuBlueButton(bg = GemixColors.Blue)
                    else Modifier.neuCircle()
                )
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                fontSize = 18.sp,
                color = if (active) Color.White else GemixColors.TextDark
            )
        }
        Text(
            text = label,
            fontSize = 11.sp,
            color = if (active) GemixColors.Blue else GemixColors.TextGrey,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
