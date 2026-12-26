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
    var profiles by remember {
        mutableStateOf(prefs.getStringSet("profiles", setOf("Profil 1"))?.toList()?.sorted() ?: listOf("Profil 1"))
    }
    var selected by remember { mutableStateOf(profiles.firstOrNull() ?: "Profil 1") }
    var screen by remember { mutableStateOf("home") }
    var newName by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://www.instagram.com/") }

    fun saveProfiles(updated: List<String>) {
        profiles = updated.distinct().sorted()
        prefs.edit().putStringSet("profiles", profiles.toSet()).apply()
        if (selected !in profiles) selected = profiles.firstOrNull() ?: ""
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(topBar = {
            TopAppBar(
                title = { Text(if (screen == "browser") "SocialDesk · $selected" else "SocialDesk") },
                navigationIcon = {
                    if (screen == "browser") TextButton(onClick = { screen = "home" }) { Text("Retour") }
                }
            )
        }) { padding ->
            if (screen == "browser") {
                Column(Modifier.fillMaxSize().padding(padding)) {
                    OutlinedTextField(
                        value = url, onValueChange = { url = it }, label = { Text("Adresse web") },
                        modifier = Modifier.fillMaxWidth().padding(8.dp), singleLine = true
                    )
                    Button(onClick = { if (!url.startsWith("http")) url = "https://$url" },
                        modifier = Modifier.padding(horizontal = 8.dp)) { Text("Charger l'adresse") }
                    BrowserView(url = url, modifier = Modifier.weight(1f))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text("Tableau de bord", style = MaterialTheme.typography.headlineMedium)
                        Text("Gérez vos profils et ouvrez un seul navigateur à la fois.")
                    }
                    item {
                        OutlinedTextField(value = newName, onValueChange = { newName = it },
                            label = { Text("Nom du nouveau profil") }, modifier = Modifier.fillMaxWidth())
                        Button(onClick = {
                            val name = newName.trim()
                            if (name.isNotEmpty() && name !in profiles) {
                                saveProfiles(profiles + name); selected = name; newName = ""
                            }
                        }, modifier = Modifier.padding(top = 8.dp)) { Text("Créer un profil") }
                    }
                    item { Text("Profils (${profiles.size})", style = MaterialTheme.typography.titleLarge) }
                    items(profiles, key = { it }) { profile ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(profile, style = MaterialTheme.typography.titleMedium)
                                    if (profile == selected) Text("Sélectionné", color = MaterialTheme.colorScheme.primary)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { selected = profile }) { Text("Sélectionner") }
                                    Button(onClick = {
                                        selected = profile; url = "https://www.instagram.com/"; screen = "browser"
                                    }) { Text("Ouvrir") }
                                    TextButton(onClick = { saveProfiles(profiles.filterNot { it == profile }) }) {
                                        Text("Supprimer")
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            "Limitation : cette version sauvegarde les noms des profils, mais les cookies et le stockage WebView sont partagés entre eux.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BrowserView(url: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            WebView(ctx).apply {
                webViewClient = WebViewClient()
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                loadUrl(url)
            }
        },
        update = { view -> if (view.url != url) view.loadUrl(url) }
    )
}
