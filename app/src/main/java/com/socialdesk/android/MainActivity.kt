package com.socialdesk.android

import android.os.Bundle
import android.util.Log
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
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import java.util.UUID

private data class SocialProfile(val id: String, val name: String)

private object GeckoRuntimeHolder {
    @Volatile private var instance: GeckoRuntime? = null
    @Volatile private var extensionInstalled: Boolean = false

    fun get(context: android.content.Context): GeckoRuntime =
        instance ?: synchronized(this) {
            instance ?: run {
                val runtimeSettings = GeckoRuntimeSettings.Builder()
                    .build()

                GeckoRuntime.create(context.applicationContext, runtimeSettings)
                    .also { instance = it }
            }
        }

    fun ensurePbnetExtension(context: android.content.Context, runtime: GeckoRuntime) {
        if (extensionInstalled) return
        synchronized(this) {
            if (extensionInstalled) return
            try {
                runtime.webExtensionController.ensureBuiltIn(
                    "resource://android/assets/extensions/pbnet/",
                    "pbnet@socialdesk"
                )
                extensionInstalled = true
                Log.d("SD-Ext", "pbnet extension installed")
            } catch (e: Exception) {
                Log.e("SD-Ext", "extension install failed", e)
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val runtime = GeckoRuntimeHolder.get(this)
        GeckoRuntimeHolder.ensurePbnetExtension(this, runtime)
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
    var address by remember { mutableStateOf("https://pr.social/tasks") }
    var status by remember { mutableStateOf("Prêt") }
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

    MaterialTheme(colorScheme = darkColorScheme()) {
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

                DisposableEffect(session) {
                    val controller = AutomationController(
                        context = context,
                        session = session,
                        onStatus = { status = it }
                    )
                    controller.start()
                    onDispose { controller.stop() }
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
                    Text(
                        status,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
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
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text("Gestion des profils", style = MaterialTheme.typography.headlineSmall)
                        Text("Un seul panneau GeckoView visible à la fois. Les profils utilisent des contextes de stockage distincts.")
                    }
                    item {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("Nom du nouveau profil") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Button(onClick = {
                            val name = newName.trim()
                            if (name.isNotEmpty() && profiles.none { it.name.equals(name, true) }) {
                                val profile = SocialProfile("sd_" + UUID.randomUUID().toString(), name)
                                prefs.edit().putString("profile_name_" + profile.id, profile.name).apply()
                                saveProfiles(profiles + profile)
                                selectedId = profile.id
                                newName = ""
                                status = "Profil créé."
                            } else status = "Choisis un nom non vide et différent."
                        }) { Text("Ajouter un profil") }
                    }
                    item { Text(status, style = MaterialTheme.typography.bodySmall) }
                    items(profiles, key = { it.id }) { profile ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(profile.name, style = MaterialTheme.typography.titleMedium)
                                    if (profile.id == selectedId) Text("Sélectionné", color = MaterialTheme.colorScheme.primary)
                                }
                                Text("ID local : " + profile.id.take(15) + "…", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Button(onClick = {
                                        selectedId = profile.id
                                        address = "https://pr.social/tasks"
                                        browserVisible = true
                                    }) { Text("Ouvrir") }
                                    OutlinedButton(onClick = {
                                        renameTarget = profile
                                        renameValue = profile.name
                                    }) { Text("Renommer") }
                                    TextButton(onClick = {
                                        if (selectedId == profile.id) {
                                            activeView?.releaseSession()
                                            activeSession?.close()
                                            activeView = null
                                            activeSession = null
                                            browserVisible = false
                                        }
                                        runtime.storageController.clearDataForSessionContext(profile.id)
                                        prefs.edit().remove("profile_name_" + profile.id).apply()
                                        saveProfiles(profiles.filterNot { it.id == profile.id })
                                        status = "Profil et données de contexte supprimés."
                                    }) { Text("Supprimer") }
                                }
                                OutlinedButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        if (selectedId == profile.id) {
                                            activeView?.releaseSession()
                                            activeSession?.close()
                                            activeView = null
                                            activeSession = null
                                            sessionGeneration++
                                        }
                                        runtime.storageController.clearDataForSessionContext(profile.id)
                                        status = "Données du contexte effacées. Le profil conserve son nom et son identifiant."
                                    }
                                ) { Text("Effacer les données du profil") }
                            }
                        }
                    }
                    item {
                        Text(
                            "Automatisation : ouvre un profil, connecte-toi à pr.social (une fois), puis navigue vers /tasks. Le contrôleur démarre automatiquement les tâches Instagram (suivre / liker), revient vérifier, et gère les pauses anti-ban.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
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
