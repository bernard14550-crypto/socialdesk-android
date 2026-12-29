package com.socialdesk.android

import androidx.compose.foundation.BorderStroke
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

private val FB_GlassBg = Color(0xFF0F1419).copy(alpha = 0.92f)
private val FB_GlassBorder = Color(0xFF2A3540)
private val FB_NeonGreen = Color(0xFF00E68A)
private val FB_NeonCyan = Color(0xFF4DF0FF)
private val FB_Gold = Color(0xFFFFC857)
private val FB_Red = Color(0xFFE63946)

@Composable
fun AutomationFloatingBubble(
    appState: AppState,
    profileId: String? = null,
    onPlay: () -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onOpenDashboard: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset(0f, 0f)) }
    var selectedTab by remember { mutableStateOf(0) }

    val isRunning = appState.isRunning.value
    val isPaused = appState.isPaused.value

    val stats = if (profileId != null) appState.stats.firstOrNull { it.profileId == profileId } else null
    val completed = stats?.validated ?: appState.globalValidated
    val total = 45
    val balance = stats?.balance ?: appState.globalBalance
    val validating = stats?.verifying ?: appState.globalVerifying
    val rejected = stats?.rejected ?: appState.globalRejected
    val profileName = if (profileId != null) {
        appState.profiles.firstOrNull { it.id == profileId }?.name ?: "Profil"
    } else {
        appState.profiles.firstOrNull { it.id == appState.currentProfileId.value }?.name ?: "Équipe Ninja"
    }

    Box(modifier = Modifier.offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }) {
        if (!expanded) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(listOf(Color(0xFF1A232E).copy(alpha = 0.95f), Color(0xFF0A0E12).copy(alpha = 0.95f)))
                    )
                    .border(width = 2.dp, brush = Brush.linearGradient(listOf(FB_NeonCyan, FB_NeonGreen)), shape = CircleShape)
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
                    Text("$completed", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("/$total", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                }
            }
        } else {
            Surface(
                modifier = Modifier.width(320.dp).pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offset += dragAmount
                    }
                },
                shape = RoundedCornerShape(26.dp),
                color = FB_GlassBg,
                border = BorderStroke(1.dp, FB_GlassBorder),
                shadowElevation = 16.dp
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(profileName, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(10.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF102028),
                                border = BorderStroke(1.dp, FB_NeonCyan.copy(alpha = 0.5f))
                            ) {
                                Text("$completed/$total",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    color = FB_NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("✕",
                            modifier = Modifier.clickable { expanded = false }.padding(4.dp),
                            color = TextSecondary, fontSize = 16.sp)
                    }

                    Text("Instagram", color = FB_NeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Medium)

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatBox("Payé", "%.2f".format(balance), FB_NeonCyan, Modifier.weight(1f))
                        StatBox("Payées", completed.toString(), FB_NeonCyan, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatBox("Vérif.", validating.toString(), FB_Gold, Modifier.weight(1f))
                        StatBox("Rejetées", rejected.toString(), FB_Red, Modifier.weight(1f))
                    }

                    Button(
                        onClick = { if (isRunning && !isPaused) onTogglePause() else onPlay() },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FB_NeonGreen, contentColor = Color(0xFF001A0F))
                    ) {
                        Text("▶", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text("Lancer PR SRY", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TabChip("PR.SOCIAL", selectedTab == 0, { selectedTab = 0 }, Modifier.weight(1f))
                        TabChip("Instagram", selectedTab == 1, { selectedTab = 1 }, Modifier.weight(1f))
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("<>", color = TextSecondary, fontSize = 14.sp)
                        Text("▢", color = TextSecondary, fontSize = 14.sp)
                        Text("👁", color = TextSecondary, fontSize = 14.sp)
                        Text("⏹",
                            modifier = Modifier.clickable { onStop() },
                            color = FB_Red, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF141C24).copy(alpha = 0.7f),
        border = BorderStroke(1.dp, FB_GlassBorder.copy(alpha = 0.7f))
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(label, color = TextSecondary, fontSize = 10.sp)
            Spacer(Modifier.height(4.dp))
            Text(value, color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TabChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color(0xFF1A3A55) else Color(0xFF141C24).copy(alpha = 0.7f),
        border = BorderStroke(1.dp, if (selected) FB_NeonCyan else FB_GlassBorder)
    ) {
        Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(text, color = if (selected) FB_NeonCyan else TextSecondary,
                fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
