package com.socialdesk.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import java.util.UUID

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

    val kyubiColors = darkColorScheme(
        primary = Color(0xFFFF6A24), onPrimary = Color(0xFF1A0B06),
        secondary = Color(0xFFFFB14A), onSecondary = Color(0xFF241106),
        tertiary = Color(0xFFE94335), background = Color(0xFF0C0B0D),
        onBackground = Color(0xFFF6F0EC), surface = Color(0xFF171417),
        onSurface = Color(0xFFF6F0EC), surfaceVariant = Color(0xFF292329),
        onSurfaceVariant = Color(0xFFD0C2BC), outline = Color(0xFF59433B)
    )
    MaterialTheme(
        colorScheme = kyubiColors,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(26.dp)
        )
    ) {
        Scaffold(
            containerColor = Color(0xFF0C0B0D),
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF171115),
                        titleContentColor = Color(0xFFFF8A3D),
                        navigationIconContentColor = Color(0xFFFFB14A)
                    ),
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                if (browserVisible && selected != null) "BOT BY SYLVAIN · " + selected.name.uppercase()
                                else "BOT BY SYLVAIN",
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text("KYŪBI EDITION", color = Color(0xFFFFB14A),
                                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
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

                Column(
                    Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Adresse web") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFF6A24),
                            focusedLabelColor = Color(0xFFFF8A3D),
                            cursorColor = Color(0xFFFF8A3D)
                        )
                    )
                    Row(
                        Modifier.fillMaxWidth(),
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
                    ProfileWorkBubble(profileId)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(26.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF24130F)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("BOT BY SYLVAIN", color = Color(0xFFFFB14A),
                                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                                Text("Gestion des profils", style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold, color = Color(0xFFFFF5EF))
                                Text("Un espace distinct pour chaque identité de navigation.",
                                    style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE4CFC5))
                                Surface(color = Color(0xFF4A1D14), shape = RoundedCornerShape(50)) {
                                    Text("🔥  KYŪBI MODE", modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        color = Color(0xFFFFB14A), style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    item {
                        Card(modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF171417)),
                            shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("NOUVEAU PROFIL", color = Color(0xFFFF8A3D),
                                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("Nom du nouveau profil") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFFFF6A24),
                                focusedLabelColor = Color(0xFFFF8A3D),
                                cursorColor = Color(0xFFFF8A3D)
                            )
                        )
                        Button(modifier = Modifier.fillMaxWidth(), onClick = {
                            val name = newName.trim()
                            if (name.isNotEmpty() && profiles.none { it.name.equals(name, true) }) {
                                val profile = SocialProfile("sd_" + UUID.randomUUID().toString(), name)
                                prefs.edit().putString("profile_name_" + profile.id, profile.name).apply()
                                saveProfiles(profiles + profile)
                                selectedId = profile.id
                                newName = ""
                                status = "Profil créé."
                            } else status = "Choisis un nom non vide et différent."
                        }, shape = RoundedCornerShape(16.dp)
                        ) { Text("Ajouter un profil", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                    item {
                        Surface(modifier = Modifier.fillMaxWidth(), color = Color(0xFF21170F),
                            shape = RoundedCornerShape(14.dp)) {
                            Text(status, modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFC078))
                        }
                    }
                    items(profiles, key = { it.id }) { profile ->
                        Card(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor =
                                if (profile.id == selectedId) Color(0xFF281711) else Color(0xFF171417)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(profile.name, style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold)
                                    if (profile.id == selectedId) {
                                        Surface(color = Color(0xFF4A2418), shape = RoundedCornerShape(50)) {
                                            Text("ACTIF", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                color = Color(0xFFFFA45B), style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Text("ID local : " + profile.id.take(15) + "…", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Button(onClick = {
                                        selectedId = profile.id
                                        address = "https://www.mozilla.org/"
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
                                ProfileWorkBubble(profile.id)
                            }
                        }
                    }
                    item {
                        Text(
                            "Protection anti-empreinte GeckoView activée pour tous les profils (Canvas/API ciblées et normalisation de certaines opérations JavaScript par le moteur). Chaque profil possède un contextId distinct pour isoler ses données de site. GeckoView 140 ne fournit pas d'API publique pour attribuer une empreinte matérielle arbitraire et différente à chaque session : les caractéristiques communes de l'appareil et du moteur peuvent donc rester visibles.",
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
            shape = RoundedCornerShape(24.dp),
            containerColor = Color(0xFF21191D),
            titleContentColor = Color(0xFFFF8A3D),
            textContentColor = Color(0xFFF6F0EC),
            title = { Text("Renommer le profil", fontWeight = FontWeight.Bold) },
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
