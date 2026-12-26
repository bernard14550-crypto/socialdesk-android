package com.socialdesk.android

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.util.UUID

private data class SocialProfile(val id: String, val name: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SocialDeskApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SocialDeskApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("socialdesk", 0) }
    val multiProfileSupported = remember {
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
    }

    fun readProfiles(): List<SocialProfile> {
        val ids = prefs.getStringSet("profile_ids", emptySet())?.toList().orEmpty()
        return ids.mapNotNull { id ->
            prefs.getString("profile_name_$id", null)?.let { SocialProfile(id, it) }
        }.sortedBy { it.name.lowercase() }
    }

    var profiles by remember {
        mutableStateOf(readProfiles().ifEmpty {
            val first = SocialProfile("sd_" + UUID.randomUUID().toString().replace("-", ""), "Profil 1")
            prefs.edit()
                .putStringSet("profile_ids", setOf(first.id))
                .putString("profile_name_${first.id}", first.name)
                .apply()
            listOf(first)
        })
    }
    var selectedId by remember { mutableStateOf(profiles.first().id) }
    var screen by remember { mutableStateOf("home") }
    var newName by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://www.instagram.com/") }
    var message by remember { mutableStateOf("") }

    fun saveProfiles(updated: List<SocialProfile>) {
        profiles = updated
        prefs.edit().putStringSet("profile_ids", updated.map { it.id }.toSet()).apply()
        if (selectedId !in updated.map { it.id }) selectedId = updated.firstOrNull()?.id.orEmpty()
    }

    val selectedProfile = profiles.firstOrNull { it.id == selectedId }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(topBar = {
            TopAppBar(
                title = { Text(if (screen == "browser") "SocialDesk · ${selectedProfile?.name ?: "Profil"}" else "SocialDesk") },
                navigationIcon = {
                    if (screen == "browser") {
                        TextButton(onClick = { screen = "home" }) { Text("Retour") }
                    }
                }
            )
        }) { padding ->
            if (screen == "browser" && selectedProfile != null) {
                Column(Modifier.fillMaxSize().padding(padding)) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Adresse web") },
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            val value = url.trim()
                            url = when {
                                value.startsWith("https://") || value.startsWith("http://") -> value
                                else -> "https://$value"
                            }
                        },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) { Text("Charger l'adresse") }
                    BrowserView(profileId = selectedProfile.id, url = url, modifier = Modifier.weight(1f))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text("Tableau de bord", style = MaterialTheme.typography.headlineMedium)
                        Text("Un seul navigateur intégré est affiché à la fois.")
                    }
                    item {
                        if (!multiProfileSupported) {
                            Text(
                                "Isolation multi-profils indisponible sur ce WebView. Mettez à jour Android System WebView/Chrome depuis Google Play. L'ouverture est désactivée pour éviter de partager les sessions.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            Text("Isolation des sessions : prise en charge par Android System WebView.")
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("Nom du nouveau profil") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val name = newName.trim()
                                if (name.isNotEmpty() && profiles.none { it.name.equals(name, true) }) {
                                    val profile = SocialProfile(
                                        "sd_" + UUID.randomUUID().toString().replace("-", ""),
                                        name
                                    )
                                    saveProfiles(profiles + profile)
                                    prefs.edit().putString("profile_name_${profile.id}", profile.name).apply()
                                    selectedId = profile.id
                                    newName = ""
                                    message = "Profil créé avec un espace de navigation indépendant."
                                } else {
                                    message = "Entre un nom différent et non vide."
                                }
                            },
                            modifier = Modifier.padding(top = 8.dp)
                        ) { Text("Créer un profil") }
                    }
                    if (message.isNotBlank()) item { Text(message, style = MaterialTheme.typography.bodySmall) }
                    item { Text("Profils (${profiles.size})", style = MaterialTheme.typography.titleLarge) }
                    items(profiles, key = { it.id }) { profile ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(profile.name, style = MaterialTheme.typography.titleMedium)
                                    if (profile.id == selectedId) Text("Sélectionné", color = MaterialTheme.colorScheme.primary)
                                }
                                Text("ID local : ${profile.id.take(11)}…", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { selectedId = profile.id }) { Text("Sélectionner") }
                                    Button(
                                        enabled = multiProfileSupported,
                                        onClick = {
                                            selectedId = profile.id
                                            url = "https://www.instagram.com/"
                                            message = ""
                                            screen = "browser"
                                        }
                                    ) { Text("Ouvrir") }
                                    TextButton(onClick = {
                                        try {
                                            if (multiProfileSupported) {
                                                ProfileStore.getInstance().deleteProfile(profile.id)
                                            }
                                            prefs.edit().remove("profile_name_${profile.id}").apply()
                                            val remaining = profiles.filterNot { it.id == profile.id }
                                            saveProfiles(remaining)
                                            message = "Profil supprimé. Ses données WebView sont programmées pour suppression."
                                        } catch (error: Exception) {
                                            message = "Suppression impossible : ferme d'abord le navigateur de ce profil. ${error.message ?: ""}"
                                        }
                                    }) { Text("Supprimer") }
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            "Chaque profil reçoit un identifiant interne unique et un espace WebView séparé (cookies, stockage web et permissions), si MULTI_PROFILE est disponible. Cet identifiant n'est pas une empreinte matérielle falsifiée.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserView(profileId: String, url: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            WebView(ctx).apply {
                // Must be the first WebView operation, before settings or navigation.
                WebViewCompat.setProfile(this, profileId)
                webViewClient = WebViewClient()
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                loadUrl(url)
            }
        },
        update = { view ->
            if (view.url != url) view.loadUrl(url)
        },
        onRelease = { view ->
            view.stopLoading()
            view.destroy()
        }
    )
}
