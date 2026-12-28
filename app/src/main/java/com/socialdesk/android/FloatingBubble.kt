package com.socialdesk.android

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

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
                    .background(
                        when {
                            isPaused -> AkatsukiGradient
                            isRunning -> ChakraGradient
                            else -> KonohaGradient
                        }
                    )
                    .border(2.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                    .clickable { expanded = true }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offset += dragAmount
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isPaused) "⏸" else if (isRunning) "⚡" else "🍥",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$" + "%.2f".format(appState.globalBalance),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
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
                            PulsingChakra(size = 26, color = if (isPaused) AkatsukiRed else if (isRunning) ChakraBlue else NarutoOrange)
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
                            color = NarutoOrange,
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
                            colors = ButtonDefaults.buttonColors(containerColor = NarutoOrange)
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
private fun StatMini(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(text = label, color = TextSecondary, fontSize = 10.sp)
    }
}
