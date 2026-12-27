package com.socialdesk.android

import android.content.Context
import android.content.Intent
import android.os.Build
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
 * Per-profile manual progress helper. It never clicks websites, follows accounts,
 * posts, submits comments, or performs other social-network actions.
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
    var progressServiceActive by remember(profileId) { mutableStateOf(false) }
    val accent = Color(0xFFFF7A2F)

    fun startProgressService() {
        val intent = Intent(context, TaskProgressForegroundService::class.java).apply {
            action = TaskProgressForegroundService.ACTION_START
            putExtra(TaskProgressForegroundService.EXTRA_PROFILE_ID, profileId)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        progressServiceActive = true
    }

    fun stopProgressService() {
        context.stopService(Intent(context, TaskProgressForegroundService::class.java))
        progressServiceActive = false
    }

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
                        Text("BOT BY SYLVAIN · $profileId", color = accent, fontWeight = FontWeight.Bold,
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
                    if (progressServiceActive) {
                        OutlinedButton(
                            onClick = { stopProgressService() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Arrêter le suivi en arrière-plan") }
                    } else {
                        Button(
                            onClick = { startProgressService() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Démarrer le suivi en arrière-plan") }
                    }
                    Text(
                        "Suivi manuel uniquement : la notification indique le profil suivi. Aucun clic automatique, abonnement, commentaire ou changement de média n'est déclenché.",
                        color = Color(0xFFBDAEA8),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
