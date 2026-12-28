package com.socialdesk.android

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AutomationFloatingBubble(
    appState: AppState,
    onPlay: () -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onOpenDashboard: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset(0f, 0f)) }

    val profileName = appState.profiles.firstOrNull { it.id == appState.currentProfileId.value }?.name ?: "Équipe Ninja"
    val isRunning = appState.isRunning.value
    val isPaused = appState.isPaused.value

    Box(modifier = Modifier.offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }) {
        if (!expanded) {
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF17121B))
                    .border(
                        width = 2.dp,
                        brush = Brush.sweepGradient(listOf(AkatsukiRed, Color(0xFF9A78B8), AkatsukiRed)),
                        shape = CircleShape
                    )
                    .clickable { expanded = true }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offset += dragAmount
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedDojutsuEye(size = 49)
                        Text(
                            text = "$" + "%.2f".format(appState.globalBalance),
                            color = TextPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isPaused -> ChakraYellow
                                    isRunning -> ChakraGreen
                                    else -> TextSecondary
                                }
                            )
                            .border(2.dp, Color(0xFF17121B), CircleShape)
                    )
                }
            }
        } else {
            Card(
                modifier = Modifier
                    .width(280.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offset += dragAmount
                        }
                    },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = NightSurface),
                elevation = CardDefaults.cardElevation(12.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimatedDojutsuEye(size = 30)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(profileName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(appState.statusText.value.take(28), color = TextSecondary, fontSize = 10.sp)
                            }
                        }
                        Text("▾", color = Color.White, fontSize = 22.sp, modifier = Modifier.clickable { expanded = false })
                    }

                    if (appState.batchMode.value) {
                        Text(
                            "🍥 Batch ${appState.batchIndex.value}/${appState.batchTotal.value}",
                            color = AkatsukiRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatMini("Solde", "$" + "%.2f".format(appState.globalBalance), ChakraGreen)
                        StatMini("Validées", appState.globalValidated.toString(), ChakraBlue)
                        StatMini("En cours", appState.globalVerifying.toString(), ChakraYellow)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { if (isRunning && !isPaused) onTogglePause() else onPlay() },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AkatsukiRedDeep)
                        ) { Text(if (isRunning && !isPaused) "⏸" else "▶", fontSize = 16.sp) }
                        OutlinedButton(
                            onClick = onTogglePause,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) { Text("⏸", fontSize = 16.sp) }
                        OutlinedButton(
                            onClick = onStop,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) { Text("⏹", fontSize = 16.sp) }
                    }

                    OutlinedButton(
                        onClick = onOpenDashboard,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) { Text("📊 Parchemin", fontSize = 12.sp) }
                }
            }
        }
    }
}


@Composable
private fun AnimatedDojutsuEye(size: Int, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "rinnegan_sharingan")
    val rotation = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eye_rotation"
    )
    val pulse = transition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.025f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eye_pulse"
    )

    Canvas(modifier = modifier.size(size.dp)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension * 0.47f * pulse.value
        val spin = rotation.value

        // Violet Rinnegan glass orb and outer aura.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF9B5DE5).copy(alpha = 0.42f), Color(0xFF7B2CBF).copy(alpha = 0.78f), Color(0xFF240046)),
                center = center,
                radius = radius * 1.08f
            ),
            radius = radius,
            center = center
        )
        drawCircle(
            color = Color(0xFFC77DFF).copy(alpha = 0.9f),
            radius = radius,
            center = center,
            style = Stroke(width = radius * 0.025f)
        )

        // Concentric Rinnegan rings.
        rotate(degrees = spin * 0.12f, pivot = center) {
            for (ring in 1..3) {
                drawCircle(
                    color = Color(0xFF240046).copy(alpha = 0.88f),
                    radius = radius * (0.86f - ring * 0.145f),
                    center = center,
                    style = Stroke(width = radius * 0.018f)
                )
            }
        }

        // Red Sharingan core.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFF4545), Color(0xFFC90000), Color(0xFF590000)),
                center = center,
                radius = radius * 0.62f
            ),
            radius = radius * 0.575f,
            center = center
        )
        drawCircle(
            color = Color(0xFF1A0000),
            radius = radius * 0.575f,
            center = center,
            style = Stroke(width = radius * 0.022f)
        )

        // Six black tomoe arranged around the inner ring.
        rotate(degrees = -spin * 0.18f, pivot = center) {
            for (index in 0..5) {
                val angle = Math.toRadians(index * 60.0 - 90.0)
                val dx = cos(angle).toFloat()
                val dy = sin(angle).toFloat()
                val markCenter = Offset(
                    center.x + dx * radius * 0.345f,
                    center.y + dy * radius * 0.345f
                )
                val markColor = Color(0xFF0A0000)
                drawCircle(markColor, radius = radius * 0.055f, center = markCenter)
                drawLine(
                    color = markColor,
                    start = Offset(markCenter.x, markCenter.y - radius * 0.045f),
                    end = Offset(
                        markCenter.x + dx * radius * 0.075f - dy * radius * 0.045f,
                        markCenter.y + dy * radius * 0.075f + dx * radius * 0.045f
                    ),
                    strokeWidth = radius * 0.07f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Central black pupil and glass highlights.
        drawCircle(Color(0xFF0A0000), radius = radius * 0.135f, center = center)
        drawOval(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.02f)),
                start = Offset(center.x - radius * 0.55f, center.y - radius * 0.72f),
                end = Offset(center.x + radius * 0.18f, center.y + radius * 0.05f)
            ),
            topLeft = Offset(center.x - radius * 0.62f, center.y - radius * 0.78f),
            size = androidx.compose.ui.geometry.Size(radius * 0.92f, radius * 0.38f)
        )
        drawCircle(Color.White.copy(alpha = 0.62f), radius = radius * 0.055f, center = Offset(center.x - radius * 0.18f, center.y - radius * 0.12f))
    }
}

@Composable
private fun StatMini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(text = label, color = TextSecondary, fontSize = 10.sp)
    }
}
