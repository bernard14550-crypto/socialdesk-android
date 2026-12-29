package com.socialdesk.android.slot

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.socialdesk.android.NarutoOrange
import com.socialdesk.android.TextPrimary
import com.socialdesk.android.TextSecondary

private val BgDeep = Color(0xFF05070A)
private val SurfaceGlass = Color(0xFF0F1419).copy(alpha = 0.72f)
private val SurfaceGlassHi = Color(0xFF141C24).copy(alpha = 0.85f)
private val GlassBorder = Color(0xFF2A3540)
private val NeonGreen = Color(0xFF00E68A)
private val NeonCyan = Color(0xFF4DF0FF)
private val GoldAccent = Color(0xFFFFC857)

@Composable
fun ProfileLauncherScreen(
    profiles: List<Pair<String, String>> = defaultProfiles(),
    slotManager: SlotManager? = null
) {
    val ctx = LocalContext.current
    val mgr = remember { slotManager ?: SlotManager(ctx.applicationContext) }

    var floatingBubbleOn by remember { mutableStateOf(true) }
    var nightModeOn by remember { mutableStateOf(true) }
    var prConnected by remember { mutableStateOf(true) }
    var igConnected by remember { mutableStateOf(true) }
    val readyCount = listOf(prConnected, igConnected).count { it }

    Box(Modifier.fillMaxSize().background(BgDeep)) {
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF04161A), BgDeep, Color(0xFF001A12)))
        ))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(GoldAccent, NarutoOrange)))
                            .border(1.5.dp, GoldAccent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Text("PR", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("PR.SOCIAL", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("× INSTAGRAM", color = GoldAccent, fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = NeonGreen.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.6f))
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(NeonGreen))
                        Spacer(Modifier.width(6.dp))
                        Text("PRÊT", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Hero
            Box(
                Modifier.fillMaxWidth().height(220.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF1A1F2A))
                    .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
            ) {
                Box(Modifier.fillMaxSize().background(
                    Brush.linearGradient(listOf(Color(0xFF2A1F3A), Color(0xFF16222E), Color(0xFF0F1A22)))
                ))
                Column(
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF2A2F3A).copy(alpha = 0.92f))
                        .border(1.dp, Color(0xFF3A4556), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("0", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("/45", color = TextSecondary, fontSize = 10.sp)
                }
                Column(
                    modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(50), color = Color(0xFF2A1F0A),
                            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f))
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("⚡", fontSize = 12.sp)
                                Spacer(Modifier.width(6.dp))
                                Text("PR.SOCIAL × INSTAGRAM", color = GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50), color = Color(0xFF102020),
                            border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f))
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(NeonGreen))
                                Spacer(Modifier.width(6.dp))
                                Text("pr.social", color = TextPrimary, fontSize = 11.sp)
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50), color = Color(0xFF0F1820),
                        border = BorderStroke(1.dp, GlassBorder)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(NeonCyan))
                            Spacer(Modifier.width(6.dp))
                            Text("instagram.com", color = TextPrimary, fontSize = 11.sp)
                        }
                    }
                }
            }

            Text("Connectez vos comptes", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp)
            Text("Connectez votre compte principal PR.SOCIAL et Instagram pour commencer.",
                color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$readyCount / 2 prêts", color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("PRÊT", color = NeonGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(Color(0xFF1A2228))
            ) {
                Box(
                    Modifier.fillMaxWidth(readyCount / 2f).height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(NeonGreen, NeonCyan)))
                )
            }

            AccountCard("01", "PR.SOCIAL", "pr.social", prConnected) { prConnected = !prConnected }
            AccountCard("02", "Instagram", "instagram.com", igConnected) { igConnected = !igConnected }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1A1608).copy(alpha = 0.8f),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f))
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text("🔒", fontSize = 16.sp)
                    Spacer(Modifier.width(8.dp))
                    Text("Multi-compte · Bientôt", color = GoldAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            ToggleCard("🟢", "Bulle flottante PR SRY",
                "Activée · Visible dans l'app et hors de l'app",
                floatingBubbleOn, { floatingBubbleOn = it }, NeonGreen)
            ToggleCard("🌙", "Mode Nuit auto (23h → 06h)",
                "Armé · 23h00 → 06h00",
                nightModeOn, { nightModeOn = it }, GoldAccent)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1A1208).copy(alpha = 0.8f),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.35f))
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🔋", fontSize = 22.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Mode veille (écran éteint)", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Réglez la batterie sur « Sans restriction » pour continuer …",
                            color = TextSecondary, fontSize = 11.sp, lineHeight = 14.sp)
                    }
                    OutlinedButton(
                        onClick = {},
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldAccent)
                    ) { Text("Autoriser", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = SurfaceGlass,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🛡", fontSize = 18.sp)
                    Spacer(Modifier.width(10.dp))
                    Text("Vos identifiants restent exclusivement dans la session officielle de chaque site.",
                        color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }

            Button(
                onClick = {
                    if (mgr.activeSlots().isEmpty()) {
                        mgr.startSlot("pr_social_main", "https://pr.social/tasks")
                    } else {
                        mgr.stopAll()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = Color(0xFF001A0F))
            ) {
                Text("▶", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Text("Démarrer PR SRY", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            Text(
                "Ouvrir le navigateur seulement",
                modifier = Modifier.fillMaxWidth().clickable {}.padding(vertical = 8.dp),
                color = TextSecondary, fontSize = 12.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AccountCard(number: String, title: String, subtitle: String, connected: Boolean, onReconnect: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceGlassHi,
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (connected) NeonGreen.copy(alpha = 0.15f) else Color(0xFF2A3038)),
                contentAlignment = Alignment.Center
            ) {
                Text(if (connected) "✓" else "?",
                    color = if (connected) NeonGreen else TextSecondary,
                    fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(number, color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Text(subtitle, color = TextSecondary, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (connected) NeonGreen else Color(0xFF6A7480)))
                    Spacer(Modifier.width(6.dp))
                    Text(if (connected) "Connecté" else "Non connecté",
                        color = if (connected) NeonGreen else TextSecondary,
                        fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
            OutlinedButton(
                onClick = onReconnect,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GlassBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) { Text("Reconnecter", fontSize = 12.sp) }
        }
    }
}

@Composable
private fun ToggleCard(icon: String, title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, accent: Color) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceGlassHi,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) { Text(icon, fontSize = 20.sp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = TextSecondary, fontSize = 11.sp, lineHeight = 14.sp)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF001A0F),
                    checkedTrackColor = accent,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = Color(0xFF2A3038)
                )
            )
        }
    }
}

/** Modifie ici les profils par défaut (nom → URL). */
fun defaultProfiles(): List<Pair<String, String>> = listOf(
    "PR.SOCIAL" to "https://pr.social/tasks",
    "Instagram" to "https://www.instagram.com",
    "facebook_compte1" to "https://www.facebook.com",
    "twitter_compte1" to "https://x.com"
)
