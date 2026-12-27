package com.socialdesk.android

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Per-profile work bubble. It is a UI-only workflow helper:
 * it never clicks websites, follows accounts, posts, or submits comments.
 */
@Composable
fun ProfileWorkBubble(profileId: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember(profileId) {
        context.getSharedPreferences("socialdesk_work_bubbles", Context.MODE_PRIVATE)
    }
    var expanded by remember(profileId) {
        mutableStateOf(prefs.getBoolean("expanded_$profileId", false))
    }
    var speed by remember(profileId) {
        mutableStateOf(prefs.getString("speed_$profileId", "Normal") ?: "Normal")
    }
    var step by remember(profileId) {
        mutableIntStateOf(prefs.getInt("step_$profileId", 0).coerceIn(0, 3))
    }
    val accent = Color(0xFFFF7A2F)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = {
                expanded = !expanded
                prefs.edit().putBoolean("expanded_$profileId", expanded).apply()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = accent)
        ) {
            Text(if (expanded) "● Bulle de travail · Réduire" else "● Ouvrir la bulle de travail")
        }

        if (expanded) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF21191D))
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("ASSISTANT · $profileId", color = accent, fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium)
                        Text("Étape ${step + 1}/4", color = Color(0xFFE8D8D0),
                            style = MaterialTheme.typography.labelSmall)
                    }
                    Text("Vitesse d'affichage", color = Color(0xFFE8D8D0),
                        style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Lent", "Normal", "Rapide").forEach { option ->
                            val selected = speed == option
                            if (selected) {
                                Button(
                                    onClick = {
                                        speed = option
                                        prefs.edit().putString("speed_$profileId", speed).apply()
                                    },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                                ) { Text(option) }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        speed = option
                                        prefs.edit().putString("speed_$profileId", speed).apply()
                                    },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                                ) { Text(option) }
                            }
                        }
                    }
                    val labels = listOf(
                        "Prêt à consulter",
                        "Consultation terminée",
                        "Vérification manuelle",
                        "Terminé"
                    )
                    Text(labels[step], color = Color.White, fontWeight = FontWeight.SemiBold)
                    LinearProgressIndicator(
                        progress = { (step + 1) / 4f },
                        modifier = Modifier.fillMaxWidth(),
                        color = accent,
                        trackColor = Color(0xFF493A3D)
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                step = 0
                                prefs.edit().putInt("step_$profileId", step).apply()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Réinitialiser") }
                        Button(
                            onClick = {
                                step = when (step) {
                                    0 -> 1
                                    1 -> 2
                                    2 -> 3
                                    else -> 0
                                }
                                prefs.edit().putInt("step_$profileId", step).apply()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(when (step) {
                                0 -> "Continuer"
                                1 -> "Vérifier"
                                2 -> "Confirmer"
                                else -> "Recommencer"
                            })
                        }
                    }
                    Text(
                        "Mode manuel : aucun clic automatique, abonnement, commentaire ou changement de média n'est déclenché.",
                        color = Color(0xFFBDAEA8),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
