package com.socialdesk.android

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.socialdesk.android.tasks.PrSocialTask
import com.socialdesk.android.tasks.TaskStatus
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

private data class SavedScript(
    val id: String,
    val name: String,
    val language: String,
    val source: String,
    val updatedAt: Long
)

@Composable
fun AdvancedToolsScreen(modifier: Modifier = Modifier, tasks: List<PrSocialTask>) {
    val context = LocalContext.current
    val scriptDirectory = remember(context) { File(context.filesDir, "script-library").apply { mkdirs() } }
    var scriptName by remember { mutableStateOf("Mon script") }
    var language by remember { mutableStateOf("JavaScript") }
    var source by remember { mutableStateOf("// Écris ou importe ton script ici") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf("Bibliothèque locale : stockage limité uniquement par l'espace disponible.") }
    var saved by remember { mutableStateOf(readScripts(scriptDirectory)) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Impossible de lire le fichier")
        }.onSuccess { text ->
            source = text
            scriptName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Script importé"
            language = extensionLanguage(scriptName, uri.toString())
            editingId = null
            notice = "Fichier importé dans l'éditeur. Enregistre-le pour l'ajouter à ta bibliothèque."
        }.onFailure { notice = "Import échoué : " + (it.message ?: "erreur inconnue") }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(source) }
                ?: error("Impossible d'écrire le fichier")
        }.onSuccess { notice = "Export terminé." }
            .onFailure { notice = "Export échoué : " + (it.message ?: "erreur inconnue") }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(Color(0xFF090D18)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("SOCIALDESK ANALYTICS", color = Color(0xFF38C8D8), fontSize = 11.sp)
            Text("Centre de pilotage", style = MaterialTheme.typography.headlineMedium)
            Text("Statistiques calculées depuis les tâches présentes sur l'appareil.", color = Color(0xFF9BA8C3), fontSize = 12.sp)
        }
        item { TaskStatusChart(tasks) }
        item { ProfileCompletionChart(tasks) }
        item {
            Text("SCRIPT STUDIO", color = Color(0xFF38C8D8), fontSize = 11.sp)
            Text("Bibliothèque de scripts", style = MaterialTheme.typography.headlineSmall)
            Text("Importe des fichiers de tout type, indique le langage et conserve autant de scripts que l'espace disponible.", color = Color(0xFF9BA8C3), fontSize = 11.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171F33)), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = scriptName, onValueChange = { scriptName = it },
                        modifier = Modifier.fillMaxWidth(), label = { Text("Nom du script") }, singleLine = true
                    )
                    OutlinedTextField(
                        value = language, onValueChange = { language = it },
                        modifier = Modifier.fillMaxWidth(), label = { Text("Langage / runtime (libre)") }, singleLine = true,
                        placeholder = { Text("JavaScript, Python, Java, Kotlin, Ruby, Go...") }
                    )
                    OutlinedTextField(
                        value = source, onValueChange = { source = it },
                        modifier = Modifier.fillMaxWidth().height(280.dp),
                        label = { Text("Code source") }, minLines = 10, maxLines = 20
                    )
                    Button(onClick = { importLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Importer un script depuis l'appareil")
                    }
                    Button(onClick = {
                        if (scriptName.isBlank() || source.isBlank()) {
                            notice = "Le nom et le contenu sont obligatoires."
                        } else runCatching {
                            val id = editingId ?: UUID.randomUUID().toString()
                            val item = SavedScript(id, scriptName.trim(), language.trim().ifBlank { "Non spécifié" }, source, System.currentTimeMillis())
                            writeScript(scriptDirectory, item)
                            editingId = id
                            saved = readScripts(scriptDirectory)
                            notice = "Script enregistré. Bibliothèque : " + saved.size + " fichier(s)."
                        }.onFailure { notice = "Enregistrement impossible : " + (it.message ?: "erreur") }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Enregistrer dans la bibliothèque") }
                    OutlinedButton(onClick = {
                        val filename = (scriptName.ifBlank { "script" }.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".txt")
                        exportLauncher.launch(filename)
                    }, modifier = Modifier.fillMaxWidth()) { Text("Exporter le code") }
                    OutlinedButton(onClick = {
                        notice = "Aucun moteur d'exécution universel n'est intégré. Choisis un runtime compatible Android et ses permissions avant toute exécution."
                    }, modifier = Modifier.fillMaxWidth()) { Text("État du moteur d'exécution") }
                    Text(notice, color = Color(0xFF38C8D8), fontSize = 11.sp)
                    Text(
                        "Les scripts sont acceptés et conservés sans plafond artificiel. Leur exécution nécessite un runtime adapté, des autorisations explicites et un environnement isolé. Aucun script importé n'est exécuté automatiquement.",
                        color = Color(0xFFFFC36A), fontSize = 10.sp
                    )
                }
            }
        }
        item { Text("BIBLIOTHÈQUE · " + saved.size + " SCRIPT(S)", color = Color(0xFF9BA8C3), fontSize = 11.sp) }
        items(saved, key = { it.id }) { item ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171F33)), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(item.name, color = Color.White)
                    Text(item.language + " · " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(item.updatedAt)),
                        color = Color(0xFF38C8D8), fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            editingId = item.id
                            scriptName = item.name
                            language = item.language
                            source = item.source
                            notice = "Script chargé dans l'éditeur."
                        }, modifier = Modifier.weight(1f)) { Text("Modifier") }
                        OutlinedButton(onClick = {
                            runCatching {
                                File(scriptDirectory, item.id + ".json").delete()
                                saved = readScripts(scriptDirectory)
                                if (editingId == item.id) editingId = null
                                notice = "Script supprimé de la bibliothèque."
                            }.onFailure { notice = "Suppression impossible." }
                        }) { Text("Supprimer") }
                    }
                }
            }
        }
    }
}

private fun readScripts(directory: File): List<SavedScript> =
    directory.listFiles { file -> file.isFile && file.extension == "json" }
        ?.mapNotNull { file ->
            runCatching {
                val json = JSONObject(file.readText())
                SavedScript(
                    json.getString("id"), json.getString("name"), json.optString("language", "Non spécifié"),
                    json.getString("source"), json.optLong("updatedAt")
                )
            }.getOrNull()
        }?.sortedByDescending { it.updatedAt } ?: emptyList()

private fun writeScript(directory: File, script: SavedScript) {
    directory.mkdirs()
    val json = JSONObject()
        .put("id", script.id)
        .put("name", script.name)
        .put("language", script.language)
        .put("source", script.source)
        .put("updatedAt", script.updatedAt)
    File(directory, script.id + ".json").writeText(json.toString())
}

private fun extensionLanguage(name: String, uri: String): String {
    val ext = (name.substringAfterLast('.', "")).ifBlank { uri.substringBefore('?').substringAfterLast('.', "") }.lowercase()
    return when (ext) {
        "js", "mjs", "cjs" -> "JavaScript"
        "py" -> "Python"
        "java" -> "Java"
        "kt", "kts" -> "Kotlin"
        "sh", "bash" -> "Bash"
        "lua" -> "Lua"
        "rb" -> "Ruby"
        "go" -> "Go"
        "rs" -> "Rust"
        "php" -> "PHP"
        "cs" -> "C#"
        "cpp", "cc", "c", "h", "hpp" -> "C/C++"
        else -> "Non spécifié"
    }
}

@Composable
private fun TaskStatusChart(tasks: List<PrSocialTask>) {
    val rows = listOf(
        "À traiter" to tasks.count { it.status == TaskStatus.QUEUED || it.status == TaskStatus.ASSIGNED || it.status == TaskStatus.REVIEW_REQUIRED },
        "En cours" to tasks.count { it.status == TaskStatus.IN_PROGRESS },
        "Vérification" to tasks.count { it.status == TaskStatus.AWAITING_VERIFICATION },
        "Validées" to tasks.count { it.status == TaskStatus.COMPLETED }
    )
    val max = rows.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171F33)), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Répartition des tâches")
            rows.forEachIndexed { index, row ->
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(row.first, color = Color(0xFF9BA8C3), fontSize = 11.sp)
                        Text(row.second.toString(), fontSize = 11.sp)
                    }
                    Canvas(Modifier.fillMaxWidth().height(9.dp)) {
                        drawRect(Color(0xFF293449), size = size)
                        drawRect(listOf(Color(0xFF8B7CFF), Color(0xFF38C8D8), Color(0xFFFFC36A), Color(0xFF5FE0B0))[index],
                            size = Size(size.width * row.second.toFloat() / max.toFloat(), size.height))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCompletionChart(tasks: List<PrSocialTask>) {
    val profiles = (1..10).map { "b" + it }
    val counts = profiles.map { id -> id to tasks.count { it.assignedProfileId == id && it.status == TaskStatus.COMPLETED } }
    val max = counts.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171F33)), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Tâches validées par profil")
            counts.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(row.first, color = Color(0xFF38C8D8), fontSize = 10.sp)
                    Canvas(Modifier.weight(1f).height(11.dp)) {
                        drawRect(Color(0xFF293449), size = size)
                        drawRect(Color(0xFF5FE0B0), size = Size(size.width * row.second.toFloat() / max.toFloat(), size.height))
                    }
                    Text(row.second.toString(), fontSize = 10.sp)
                }
            }
        }
    }
}
