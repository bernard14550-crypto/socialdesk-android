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

    val profileName = appState.profiles.firstOrNull { it.id == appState.currentProfileId.value }?.name ?: "Batch"
    val isRunning = appState.isRunning.value
    val isPaused = appState.isPaused.value

    val bubbleBrush = when {
        isPaused -> Brush.linearGradient(listOf(Color(0xFFFF9800), Color(0xFFFF5722)))
        isRunning -> Brush.linearGradient(listOf(Color(0xFF00C853), Color(0xFF00BFA5)))
        else -> Brush.linearGradient(listOf(Color(0xFF2979FF), Color(0xFF00B0FF)))
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
    ) {
        if (!expanded) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(bubbleBrush)
                    .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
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
                        text = if (isPaused) "⏸" else if (isRunning) "▶" else "●",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$" + String.format("%.2f", appState.globalBalance),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            Card(
                modifier = Modifier
                    .width(270.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offset += dragAmount
                        }
                    },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B22)),
                elevation = CardDefaults.cardElevation(10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = profileName,
                                color = Color(0xFFE6EDF3),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = appState.statusText.value.take(28),
                                color = Color(0xFF9DA7B3),
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = "▾",
                            color = Color.White,
                            fontSize = 20.sp,
                            modifier = Modifier.clickable { expanded = false }
                        )
                    }

                    if (appState.batchMode.value) {
                        Text(
                            text = "Batch ${appState.batchIndex.value}/${appState.batchTotal.value}",
                            color = Color(0xFF00D1B2),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatMini("Solde", "$" + String.format("%.2f", appState.globalBalance))
                        StatMini("Validées", appState.globalValidated.toString())
                        StatMini("En cours", appState.globalVerifying.toString())
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                if (isRunning && !isPaused) onTogglePause() else onPlay()
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            Text(if (isRunning && !isPaused) "⏸" else "▶", fontSize = 16.sp)
                        }
                        OutlinedButton(
                            onClick = onTogglePause,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            Text("⏸", fontSize = 16.sp)
                        }
                        OutlinedButton(
                            onClick = onStop,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            Text("⏹", fontSize = 16.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenDashboard,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        Text("📊 Tableau de bord", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = Color(0xFF4F8EF7), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(text = label, color = Color(0xFF9DA7B3), fontSize = 10.sp)
    }
}
