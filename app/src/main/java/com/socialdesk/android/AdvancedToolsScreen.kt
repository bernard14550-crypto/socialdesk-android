package com.socialdesk.android

import android.content.Context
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

private data class SavedScript(val name: String, val language: String, val source: String)

@Composable
fun AdvancedToolsScreen(modifier: Modifier = Modifier, tasks: List<PrSocialTask>) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("socialdesk_scripts", Context.MODE_PRIVATE) }
    val languages = listOf("JavaScript", "Python", "Java", "Kotlin", "Bash", "Lua")
    var languageIndex by remember { mutableIntStateOf(0) }
    var scriptName by remember { mutableStateOf("Mon script") }
    var source by remember { mutableStateOf("// Écris ton script ici") }
    var notice by remember { mutableStateOf("Les scripts sont enregistrés localement.") }
    var saved by remember {
        mutableStateOf(runCatching {
            val a = JSONArray(prefs.getString("scripts", "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                SavedScript(o.optString("name"), o.optString("language"), o.optString("source"))
            }
        }.getOrDefault(emptyList()))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(Color(0xFF090D18)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("ANALYTICS STUDIO", color = Color(0xFF38C8D8), fontSize = 11.sp)
            Text("Vue d'ensemble", style = MaterialTheme.typography.headlineMedium)
            Text("Graphiques basés sur les tâches enregistrées localement.", color = Color(0xFF9BA8C3), fontSize = 12.sp)
        }
        item { TaskStatusChart(tasks) }
        item { ProfileCompletionChart(tasks) }
        item {
            Text("SCRIPT STUDIO", color = Color(0xFF38C8D8), fontSize = 11.sp)
            Text("Éditeur multi-langage", style = MaterialTheme.typography.headlineSmall)
            Text("JavaScript · Python · Java · Kotlin · Bash · Lua", color = Color(0xFF9BA8C3), fontSize = 11.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171F33)), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(scriptName, { scriptName = it }, Modifier.fillMaxWidth(), label = { Text("Nom du script") }, singleLine = true)
                    OutlinedButton(onClick = { languageIndex = (languageIndex + 1) % languages.size }) {
                        Text("Langage : " + languages[languageIndex] + " · changer")
                    }
                    OutlinedTextField(
                        source, { source = it }, Modifier.fillMaxWidth().height(250.dp),
                        label = { Text("Code source") }, minLines = 9, maxLines = 16
                    )
                    Button(onClick = {
                        if (scriptName.isBlank() || source.isBlank()) {
                            notice = "Ajoute un nom et du code."
                        } else {
                            val current = SavedScript(scriptName.trim(), languages[languageIndex], source)
                            saved = (saved.filterNot { it.name == current.name } + current).takeLast(30)
                            val array = JSONArray()
                            saved.forEach { s ->
                                array.put(JSONObject().put("name", s.name).put("language", s.language).put("source", s.source))
                            }
                            prefs.edit().putString("scripts", array.toString()).apply()
                            notice = "Script enregistré sur cet appareil."
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Enregistrer") }
                    OutlinedButton(onClick = {
                        notice = "Moteur d'exécution non embarqué pour " + languages[languageIndex] + ". Le script reste stocké sans être exécuté."
                    }, modifier = Modifier.fillMaxWidth()) { Text("Vérifier le moteur disponible") }
                    Text(notice, color = Color(0xFF38C8D8), fontSize = 11.sp)
                    Text(
                        "Sécurité : cette version n'exécute pas de code importé ou collé. Un moteur sandboxé et des permissions explicites seront nécessaires avant l'exécution.",
                        color = Color(0xFFFFC36A), fontSize = 10.sp
                    )
                }
            }
        }
        item { Text("SCRIPTS ENREGISTRÉS · " + saved.size, color = Color(0xFF9BA8C3), fontSize = 11.sp) }
        items(saved, key = { it.name }) { s ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171F33))) {
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name)
                        Text(s.language, color = Color(0xFF38C8D8), fontSize = 10.sp)
                    }
                    OutlinedButton(onClick = {
                        scriptName = s.name
                        languageIndex = languages.indexOf(s.language).coerceAtLeast(0)
                        source = s.source
                        notice = "Script chargé dans l'éditeur."
                    }) { Text("Ouvrir") }
                }
            }
        }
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
