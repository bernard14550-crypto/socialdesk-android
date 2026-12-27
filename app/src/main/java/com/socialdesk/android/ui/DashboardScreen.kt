package com.socialdesk.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class ProfileUiModel(
    val id: String,
    val name: String,
    val selected: Boolean
)

@Composable
fun DashboardScreen(
    modifier: Modifier = Modifier,
    profiles: List<ProfileUiModel>,
    newProfileName: String,
    onNewProfileNameChange: (String) -> Unit,
    onCreateProfile: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onRenameProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    assistantRunning: Boolean,
    onAssistantToggle: () -> Unit,
    bubbleEnabled: Boolean,
    onBubbleEnabledChange: (Boolean) -> Unit,
    nightModeEnabled: Boolean,
    onNightModeEnabledChange: (Boolean) -> Unit,
    batteryOptimizationEnabled: Boolean,
    onBatteryOptimizationChange: (Boolean) -> Unit,
    statusMessage: String
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("SOCIALDESK", color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("Espace de travail", style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold)
                }
                Surface(shape = RoundedCornerShape(50), color = Color(0xFF17352D)) {
                    Text(
                        if (assistantRunning) "● ACTIF" else "● EN PAUSE",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Assistant · aperçu", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        if (assistantRunning) "Mode aperçu activé. Le service en arrière-plan sera ajouté dans la prochaine étape."
                        else "Le tableau de bord est prêt. Le pilotage en arrière-plan n’est pas encore activé.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onAssistantToggle,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (assistantRunning) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.primary,
                            contentColor = if (assistantRunning) MaterialTheme.colorScheme.onSecondary
                            else MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(if (assistantRunning) "Désactiver l’aperçu" else "Activer l’aperçu")
                    }
                    Text(statusMessage, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Text("Comptes et services", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        item {
            ServiceStatusCard(
                title = "pr.social",
                subtitle = "Navigation et tâches disponibles dans le navigateur",
                status = "À connecter manuellement"
            )
        }
        item {
            ServiceStatusCard(
                title = "Instagram",
                subtitle = "Ouverture et navigation avec intervention humaine",
                status = "Connexion manuelle"
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Profils", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${profiles.size} configuré(s)", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newProfileName,
                        onValueChange = onNewProfileNameChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nom du nouveau profil") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    Button(onClick = onCreateProfile, modifier = Modifier.fillMaxWidth()) {
                        Text("＋ Ajouter un profil")
                    }
                }
            }
        }
        items(profiles, key = { it.id }) { profile ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (profile.selected) Color(0xFF182923)
                    else MaterialTheme.colorScheme.surface
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(profile.name, fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleMedium)
                            Text(if (profile.selected) "Profil sélectionné" else "Profil indépendant",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall)
                        }
                        if (profile.selected) Text("ACTIF", color = MaterialTheme.colorScheme.primary,
                            fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onOpenProfile(profile.id) }, modifier = Modifier.weight(1f)) {
                            Text("Ouvrir")
                        }
                        OutlinedButton(onClick = { onRenameProfile(profile.id) },
                            modifier = Modifier.weight(1f)) { Text("Renommer") }
                        OutlinedButton(onClick = { onDeleteProfile(profile.id) }) { Text("Supprimer") }
                    }
                }
            }
        }
        item {
            Text("Préférences", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    PreferenceRow("Bulle flottante", "Afficher les commandes rapides",
                        bubbleEnabled, onBubbleEnabledChange)
                    Divider(color = MaterialTheme.colorScheme.outline)
                    PreferenceRow("Mode nuit", "Plage prévue : 23 h – 06 h",
                        nightModeEnabled, onNightModeEnabledChange)
                    Divider(color = MaterialTheme.colorScheme.outline)
                    PreferenceRow("Optimisation batterie", "Réduire l’activité en arrière-plan",
                        batteryOptimizationEnabled, onBatteryOptimizationChange)
                }
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF17211F)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Confidentialité", color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold)
                    Text(
                        "Chaque profil conserve son identifiant GeckoView et son propre contexte de stockage. " +
                            "Le changement de nom ne réinitialise ni les cookies ni les données du profil.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun ServiceStatusCard(title: String, subtitle: String, status: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
            Text(status, color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun PreferenceRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
