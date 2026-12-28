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
import androidx.compose.ui.graphics.Path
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
    val transition = rememberInfiniteTransition(label = "sharingan_rinnegan")
    val rotation = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eye_rotation"
    )
    val rinneganBlend = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eye_transition"
    )
    val pulse = transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eye_glow"
    )

    val spin = rotation.value
    val rinnegan = rinneganBlend.value
    val scale = pulse.value

    Canvas(modifier = modifier.size(size.dp)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension * 0.46f
        val sharinganAlpha = 1f - rinnegan
        val rinneganAlpha = rinnegan

        // Low-intensity aura and dark iris base.
        drawCircle(
            color = Color(0xFF9B405A).copy(alpha = 0.10f + rinneganAlpha * 0.08f),
            radius = radius * scale * 1.08f,
            center = center
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF56303F), Color(0xFF1A101B), Color(0xFF09090F)),
                center = center,
                radius = radius * 1.15f
            ),
            radius = radius * 0.98f,
            center = center
        )
        drawCircle(
            color = Color(0xFFD18B9B).copy(alpha = 0.72f),
            radius = radius * 0.98f,
            center = center,
            style = Stroke(width = radius * 0.045f)
        )

        // Sharingan: three tomoe rotating slowly around the pupil.
        drawCircle(
            color = Color(0xFFE05A70).copy(alpha = sharinganAlpha * 0.92f),
            radius = radius * 0.77f,
            center = center,
            style = Stroke(width = radius * 0.075f)
        )
        rotate(degrees = -spin * 0.55f, pivot = center) {
            for (index in 0..2) {
                val angle = Math.toRadians(index * 120.0)
                val directionX = cos(angle).toFloat()
                val directionY = sin(angle).toFloat()
                val tomoeCenter = Offset(
                    center.x + directionX * radius * 0.55f,
                    center.y + directionY * radius * 0.55f
                )
                val tomoeColor = Color(0xFF100A12).copy(alpha = sharinganAlpha)
                drawCircle(tomoeColor, radius = radius * 0.105f, center = tomoeCenter)
                drawLine(
                    color = tomoeColor,
                    start = Offset(
                        tomoeCenter.x - directionX * radius * 0.02f,
                        tomoeCenter.y - directionY * radius * 0.02f
                    ),
                    end = Offset(
                        tomoeCenter.x + directionX * radius * 0.16f - directionY * radius * 0.035f,
                        tomoeCenter.y + directionY * radius * 0.16f + directionX * radius * 0.035f
                    ),
                    strokeWidth = radius * 0.10f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Rinnegan: soft violet concentric rings and six small marks.
        rotate(degrees = spin * 0.22f, pivot = center) {
            for (ring in 1..4) {
                drawCircle(
                    color = Color(0xFFC3A2E8).copy(alpha = rinneganAlpha * 0.82f),
                    radius = radius * (0.19f + ring * 0.15f),
                    center = center,
                    style = Stroke(width = radius * 0.035f)
                )
            }
            for (index in 0..5) {
                val angle = Math.toRadians(index * 60.0)
                val markCenter = Offset(
                    center.x + cos(angle).toFloat() * radius * 0.59f,
                    center.y + sin(angle).toFloat() * radius * 0.59f
                )
                drawCircle(
                    color = Color(0xFFE5D8F1).copy(alpha = rinneganAlpha * 0.9f),
                    radius = radius * 0.035f,
                    center = markCenter
                )
            }
        }

        // Shared dark pupil keeps both eye patterns visually connected.
        drawCircle(
            color = Color(0xFF08070C),
            radius = radius * 0.19f,
            center = center
        )
        drawCircle(
            color = Color(0xFFE8D9EF).copy(alpha = rinneganAlpha * 0.85f),
            radius = radius * 0.055f,
            center = center
        )
    }
}

@Composable
private fun StatMini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(text = label, color = TextSecondary, fontSize = 10.sp)
    }
}
