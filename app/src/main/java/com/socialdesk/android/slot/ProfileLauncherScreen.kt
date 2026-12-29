package com.socialdesk.android.slot

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Écran de lancement des 5 profils.
 * Chaque bouton lance/arrête UN slot en arrière-plan, indépendamment des autres.
 * Le bot continue de tourner dans son processus même si tu changes d'écran.
 */
@Composable
fun ProfileLauncherScreen(
    profiles: List<Pair<String, String>> = defaultProfiles(),
    slotManager: SlotManager? = null
) {
    val ctx = LocalContext.current
    val mgr = remember { slotManager ?: SlotManager(ctx.applicationContext) }
    var tick by remember { mutableStateOf(0) } // force recomposition

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Profils (lancement en arrière-plan)",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Chaque profil tourne dans son propre processus Android.",
            style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(16.dp))

        profiles.forEachIndexed { idx, (name, url) ->
            val slotId = idx + 1
            val isActive = mgr.isActive(slotId)
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isActive)
                        MaterialTheme.colorScheme.primaryContainer
                    else
                        MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(name, fontWeight = FontWeight.SemiBold)
                        Text(url, style = MaterialTheme.typography.bodySmall)
                        Text(
                            if (isActive) "● ACTIF (slot $slotId)" else "○ inactif (slot $slotId)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            if (isActive) {
                                mgr.stopSlot(slotId)
                            } else {
                                mgr.startSlot("${name}_${System.currentTimeMillis()}", url)
                            }
                            tick++ // recomposition
                        }
                    ) {
                        Text(if (isActive) "Arrêter" else "Lancer")
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { mgr.stopAll(); tick++ },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Tout arrêter") }
    }
}

/** Modifie ici les profils par défaut (nom → URL). */
fun defaultProfiles(): List<Pair<String, String>> = listOf(
    "facebook_compte1" to "https://www.facebook.com",
    "facebook_compte2" to "https://www.facebook.com",
    "twitter_compte1"  to "https://x.com",
    "instagram_compte1" to "https://www.instagram.com",
    "pr_social_compte1" to "https://pr.social"
)
