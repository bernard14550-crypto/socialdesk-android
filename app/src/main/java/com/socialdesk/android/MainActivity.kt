package com.socialdesk.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import java.util.UUID
import com.socialdesk.android.ui.DashboardScreen
import com.socialdesk.android.ui.ProfileUiModel
import com.socialdesk.android.ui.SocialDeskTheme

private data class SocialProfile(val id: String, val name: String)

private object GeckoRuntimeHolder {
    @Volatile private var instance: GeckoRuntime? = null

    fun get(context: android.content.Context): GeckoRuntime =
        instance ?: synchronized(this) {
            instance ?: run {
                // GeckoRuntime settings are process-wide in GeckoView. Enable the
                // engine's supported fingerprinting defenses before creating it.
                val runtimeSettings = org.mozilla.geckoview.GeckoRuntimeSettings.Builder()
                    .build()
                    .apply {
                        setFingerprintingProtection(true)
                        setFingerprintingProtectionPrivateBrowsing(true)
                        setFdlibmMathEnabled(true)
                    }

                GeckoRuntime.create(context.applicationContext, runtimeSettings)
                    .also { instance = it }
            }
        }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SocialDeskBrowserApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SocialDeskBrowserApp() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("socialdesk_profiles", android.content.Context.MODE_PRIVATE)
    }
    val runtime = remember { GeckoRuntimeHolder.get(context) }

    fun readProfiles(): List<SocialProfile> {
        val ids = prefs.getStringSet("profile_ids", emptySet())?.toList().orEmpty()
        return ids.mapNotNull { id ->
            prefs.getString("profile_name_$id", null)?.let { SocialProfile(id, it) }
        }.sortedBy { it.name.lowercase() }
    }

    var profiles by remember {
        mutableStateOf(readProfiles().ifEmpty {
            val first = SocialProfile("sd_" + UUID.randomUUID().toString(), "Profil 1")
            prefs.edit().putStringSet("profile_ids", setOf(first.id))
                .putString("profile_name_" + first.id, first.name).apply()
            listOf(first)
        })
    }
    var selectedId by remember { mutableStateOf(profiles.firstOrNull()?.id) }
    var browserVisible by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("https://www.mozilla.org/") }
    var status by remember { mutableStateOf("Prêt") }
    var assistantRunning by remember { mutableStateOf(false) }
    var bubbleEnabled by remember { mutableStateOf(prefs.getBoolean("bubble_enabled", false)) }
    var nightModeEnabled by remember { mutableStateOf(prefs.getBoolean("night_mode_enabled", false)) }
    var batteryOptimizationEnabled by remember { mutableStateOf(prefs.getBoolean("battery_optimization_enabled", false)) }
    var renameTarget by remember { mutableStateOf<SocialProfile?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var sessionGeneration by remember { mutableIntStateOf(0) }
    var activeSession by remember { mutableStateOf<GeckoSession?>(null) }
    var activeView by remember { mutableStateOf<GeckoView?>(null) }

    fun saveProfiles(updated: List<SocialProfile>) {
        profiles = updated
        prefs.edit().putStringSet("profile_ids", updated.map { it.id }.toSet()).apply()
        if (selectedId !in updated.map { it.id }) {
            selectedId = updated.firstOrNull()?.id
            browserVisible = false
        }
    }

    val selected = profiles.firstOrNull { it.id == selectedId }

    SocialDeskTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(if (browserVisible && selected != null)
                            "SocialDesk Browser · " + selected.name
                        else "SocialDesk Browser")
                    },
                    navigationIcon = {
                        if (browserVisible) TextButton(onClick = { browserVisible = false }) {
                            Text("Profils")
                        }
                    }
                )
            }
        ) { padding ->
            if (browserVisible && selected != null) {
                val profileId = selected.id
                val session = remember(profileId, sessionGeneration) {
                    val settings = GeckoSessionSettings.Builder()
                        .contextId(profileId)
                        .usePrivateMode(false)
                        .useTrackingProtection(true)
                        .build()
                    GeckoSession(settings).also {
                        it.open(runtime)
                        activeSession = it
                    }
                }

                Column(Modifier.fillMaxSize().padding(padding)) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Adresse web") },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        singleLine = true
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(onClick = {
                            val value = address.trim()
                            val normalized = if (value.startsWith("https://", true) ||
                                value.startsWith("http://", true)) value else "https://" + value
                            address = normalized
                            session.loadUri(normalized)
                        }) { Text("Aller") }
                        OutlinedButton(onClick = { session.goBack() }) { Text("←") }
                        OutlinedButton(onClick = { session.goForward() }) { Text("→") }
                        OutlinedButton(onClick = { session.reload() }) { Text("↻") }
                    }
                    key(profileId, sessionGeneration) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize().weight(1f),
                            factory = { ctx ->
                                GeckoView(ctx).also { view ->
                                    view.setSession(session)
                                    activeView = view
                                    session.loadUri(address)
                                }
                            },
                            update = { view ->
                                if (view.getSession() !== session) {
                                    view.releaseSession()
                                    view.setSession(session)
                                }
                                activeView = view
                            },
                            onRelease = { view ->
                                view.releaseSession()
                                session.close()
                                if (activeView === view) activeView = null
                                if (activeSession === session) activeSession = null
                            }
                        )
                    }
                }
            } else {
                DashboardScreen(
                    modifier = Modifier.padding(padding),
                    profiles = profiles.map { ProfileUiModel(it.id, it.name, it.id == selectedId) },
                    newProfileName = newName,
                    onNewProfileNameChange = { newName = it },
                    onCreateProfile = {
                        val name = newName.trim()
                        if (name.isNotEmpty() && profiles.none { it.name.equals(name, true) }) {
                            val profile = SocialProfile("sd_" + UUID.randomUUID().toString(), name)
                            prefs.edit().putString("profile_name_" + profile.id, profile.name).apply()
                            saveProfiles(profiles + profile)
                            selectedId = profile.id
                            newName = ""
                            status = "Profil créé."
                        } else status = "Choisis un nom non vide et différent."
                    },
                    onOpenProfile = { profileId ->
                        selectedId = profileId
                        address = "https://www.mozilla.org/"
                        browserVisible = true
                    },
                    onRenameProfile = { profileId ->
                        profiles.firstOrNull { it.id == profileId }?.let {
                            renameTarget = it
                            renameValue = it.name
                        }
                    },
                    onDeleteProfile = { profileId ->
                        val profile = profiles.firstOrNull { it.id == profileId }
                        if (profile != null) {
                            if (selectedId == profileId) {
                                activeView?.releaseSession()
                                activeSession?.close()
                                activeView = null
                                activeSession = null
                                browserVisible = false
                            }
                            runtime.storageController.clearDataForSessionContext(profileId)
                            prefs.edit().remove("profile_name_" + profileId).apply()
                            saveProfiles(profiles.filterNot { it.id == profileId })
                            status = "Profil et données de contexte supprimés."
                        }
                    },
                    assistantRunning = assistantRunning,
                    onAssistantToggle = {
                        assistantRunning = !assistantRunning
                        status = if (assistantRunning) "Assistant démarré." else "Assistant mis en pause."
                    },
                    bubbleEnabled = bubbleEnabled,
                    onBubbleEnabledChange = {
                        bubbleEnabled = it
                        prefs.edit().putBoolean("bubble_enabled", it).apply()
                        status = "Préférence enregistrée. La bulle système sera activée dans l’étape service."
                    },
                    nightModeEnabled = nightModeEnabled,
                    onNightModeEnabledChange = {
                        nightModeEnabled = it
                        prefs.edit().putBoolean("night_mode_enabled", it).apply()
                    },
                    batteryOptimizationEnabled = batteryOptimizationEnabled,
                    onBatteryOptimizationChange = {
                        batteryOptimizationEnabled = it
                        prefs.edit().putBoolean("battery_optimization_enabled", it).apply()
                    },
                    statusMessage = status
                )
            }
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Renommer le profil") },
            text = {
                OutlinedTextField(value = renameValue, onValueChange = { renameValue = it },
                    singleLine = true, label = { Text("Nouveau nom") })
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = renameTarget
                    val name = renameValue.trim()
                    if (target != null && name.isNotEmpty() &&
                        profiles.none { it.id != target.id && it.name.equals(name, true) }) {
                        prefs.edit().putString("profile_name_" + target.id, name).apply()
                        saveProfiles(profiles.map { if (it.id == target.id) it.copy(name = name) else it })
                        status = "Profil renommé."
                    } else status = "Nom invalide ou déjà utilisé."
                    renameTarget = null
                }) { Text("Enregistrer") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Annuler") }
            }
        )
    }
}
