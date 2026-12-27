package com.socialdesk.android

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.socialdesk.android.background.SocialDeskService
import com.socialdesk.android.browser.GeckoRuntimeHolder
import com.socialdesk.android.browser.GeckoSessionManager
import com.socialdesk.android.data.ProfileRepository
import com.socialdesk.android.data.SocialProfile
import com.socialdesk.android.tasks.ProfileTaskCoordinator
import com.socialdesk.android.tasks.ProfileWorkState
import com.socialdesk.android.tasks.PrSocialTask
import com.socialdesk.android.tasks.TaskQueueRepository
import com.socialdesk.android.tasks.TaskStatus
import org.mozilla.geckoview.GeckoSession

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            SocialDeskApp(
                repository = ProfileRepository(applicationContext),
                sessionManager = GeckoSessionManager.get(applicationContext),
                initialProfileId = intent.getStringExtra(SocialDeskService.EXTRA_PROFILE_ID)
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }
}

private enum class DeskScreen { DASHBOARD, BROWSER, ANALYTICS_SCRIPTS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SocialDeskApp(
    repository: ProfileRepository,
    sessionManager: GeckoSessionManager,
    initialProfileId: String? = null
) {
    val context = LocalContext.current
    val taskCoordinator = remember { ProfileTaskCoordinator(context) }
    val taskQueue = remember { TaskQueueRepository(context) }
    var tasks by remember { mutableStateOf(taskQueue.getAll()) }
    var taskDraft by remember { mutableStateOf("") }
    var profiles by remember { mutableStateOf(repository.ensureTenProfiles()) }
    val startProfileId = initialProfileId?.takeIf { id -> profiles.any { it.id == id } }
        ?: profiles.first().id
    var selectedId by remember { mutableStateOf(startProfileId) }
    var screen by remember { mutableStateOf(
        if (initialProfileId != null) DeskScreen.BROWSER else DeskScreen.DASHBOARD
    ) }
    var serviceRunning by remember { mutableStateOf(SocialDeskService.isRunning) }
    var profileStates by remember { mutableStateOf(profiles.associate { it.id to taskCoordinator.getState(it.id) }) }
    var availableMoney by remember { mutableStateOf(context.getSharedPreferences("socialdesk_dashboard", android.content.Context.MODE_PRIVATE).getString("available_money", "0.00") ?: "0.00") }
    var clearTarget by remember { mutableStateOf<SocialProfile?>(null) }

    val selectedProfile = profiles.firstOrNull { it.id == selectedId }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF8B7CFF),
            secondary = Color(0xFF38C8D8),
            background = Color(0xFF090D18),
            surface = Color(0xFF141B2B),
            surfaceVariant = Color(0xFF202A3D),
            onBackground = Color(0xFFF4F6FF),
            onSurface = Color(0xFFF4F6FF)
        )
    ) {
        Scaffold(
            topBar = {
                if (screen != DeskScreen.BROWSER) TopAppBar(
                    title = {
                        Column {
                            Text("SOCIALDESK", fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                            Text(
                                if (screen == DeskScreen.BROWSER && selectedProfile != null)
                                    "NAVIGATEUR · ${selectedProfile.name}"
                                else "MULTI-PROFILE CONTROL CENTER",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.secondary,
                                letterSpacing = 1.sp
                            )
                        }
                    },
                    navigationIcon = {
                        if (screen != DeskScreen.DASHBOARD) {
                            TextButton(onClick = { screen = DeskScreen.DASHBOARD }) {
                                Text("‹ Tableau")
                            }
                        }
                    },
                    actions = {
                        if (screen != DeskScreen.BROWSER) {
                            TextButton(onClick = {
                                screen = if (screen == DeskScreen.ANALYTICS_SCRIPTS) DeskScreen.DASHBOARD
                                    else DeskScreen.ANALYTICS_SCRIPTS
                            }) {
                                Text(if (screen == DeskScreen.ANALYTICS_SCRIPTS) "Tableau" else "Analyses + Scripts")
                            }
                        }
                    }
                )
            }
        ) { padding ->
            when (screen) {
                DeskScreen.DASHBOARD -> DashboardScreen(
                    modifier = Modifier.padding(padding),
                    profiles = profiles,
                    sessionManager = sessionManager,
                    taskCoordinator = taskCoordinator,
                    tasks = tasks,
                    profileStates = profileStates,
                    availableMoney = availableMoney,
                    onMoneyChange = { value ->
                        availableMoney = value
                        context.getSharedPreferences("socialdesk_dashboard", android.content.Context.MODE_PRIVATE)
                            .edit().putString("available_money", value).apply()
                    },
                    taskDraft = taskDraft,
                    onTaskDraftChange = { taskDraft = it },
                    onImportTasks = {
                        taskQueue.addFromText(taskDraft)
                        taskQueue.assignQueued(profiles.map { it.id })
                        tasks = taskQueue.getAll()
                        taskDraft = ""
                        taskCoordinator.log("Tâches analysées et distribuées aux profils disponibles.")
                    },
                    onOpenPlatformVerification = { profileId ->
                        val profile = profiles.firstOrNull { it.id == profileId }
                        if (profile != null) {
                            val tasksUrl = "https://pr.social/tasks?net=instagram"
                            repository.saveLastUrl(profileId, tasksUrl)
                            SocialDeskService.start(context, profileId)
                            sessionManager.load(profile.copy(lastUrl = tasksUrl), tasksUrl)
                            selectedId = profileId
                            profileStates = profileStates + (profileId to ProfileWorkState.SESSION_OPEN)
                            screen = DeskScreen.BROWSER
                        }
                    },
                    onTaskStatus = { taskId, status ->
                        val task = tasks.firstOrNull { it.id == taskId }
                        val profileId = task?.assignedProfileId
                        if (status == TaskStatus.IN_PROGRESS && profileId != null &&
                            profileStates[profileId] == ProfileWorkState.PAUSED) {
                            taskCoordinator.log(profileId + " est en pause ; reprends le profil avant de traiter cette tâche.")
                        } else {
                            val note = when (status) {
                                TaskStatus.IN_PROGRESS ->
                                    "Profil ouvert. Effectue l'action demandée manuellement, puis reviens sur PR.SOCIAL."
                                TaskStatus.AWAITING_VERIFICATION ->
                                    "Action signalée comme effectuée. Vérifie la tâche dans PR.SOCIAL ; en attente de son acceptation."
                                TaskStatus.COMPLETED ->
                                    "Validation PR.SOCIAL confirmée manuellement par l'utilisateur."
                                else -> ""
                            }
                            taskQueue.updateStatus(taskId, status, note)
                            tasks = taskQueue.getAll()
                            if (profileId != null && status == TaskStatus.IN_PROGRESS) {
                                SocialDeskService.openTask(context, profileId, taskId)
                                selectedId = profileId
                                screen = DeskScreen.BROWSER
                                profileStates = profileStates + (profileId to ProfileWorkState.SESSION_OPEN)
                            } else if (profileId != null && status == TaskStatus.COMPLETED) {
                                selectedId = profileId
                                screen = DeskScreen.BROWSER
                                profileStates = profileStates + (profileId to ProfileWorkState.SESSION_OPEN)
                                SocialDeskService.advanceToNextTask(context, profileId)
                            }
                            if (status == TaskStatus.AWAITING_VERIFICATION) {
                                taskCoordinator.log((profileId ?: "Tâche") + " : attente de la vérification PR.SOCIAL.")
                            }
                        }
                    },
                    onOpen = { profile ->
                        if (!Settings.canDrawOverlays(context)) {
                            context.startActivity(Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + context.packageName)
                            ))
                        } else {
                            selectedId = profile.id
                            SocialDeskService.start(context, profile.id)
                            serviceRunning = true
                            if (!sessionManager.isOpen(profile.id)) sessionManager.load(profile, profile.lastUrl)
                            screen = DeskScreen.BROWSER
                            profileStates = profileStates + (profile.id to ProfileWorkState.SESSION_OPEN)
                        }
                    },
                    onToggleProfile = { profile ->
                        val paused = profileStates[profile.id] == ProfileWorkState.PAUSED
                        if (paused) {
                            SocialDeskService.resumeProfile(context, profile.id)
                            taskCoordinator.setState(profile.id, ProfileWorkState.SESSION_OPEN)
                            profileStates = profileStates + (profile.id to ProfileWorkState.SESSION_OPEN)
                        } else {
                            SocialDeskService.pauseProfile(context, profile.id)
                            taskCoordinator.setState(profile.id, ProfileWorkState.PAUSED)
                            profileStates = profileStates + (profile.id to ProfileWorkState.PAUSED)
                        }
                    },
                    onClear = { clearTarget = it }
                )

                DeskScreen.ANALYTICS_SCRIPTS -> {
                    AdvancedToolsScreen(
                        modifier = Modifier.padding(padding),
                        tasks = tasks
                    )
                }

                DeskScreen.BROWSER -> {
                    if (selectedProfile != null) {
                        BrowserScreen(
                            modifier = Modifier.padding(padding),
                            profile = selectedProfile,
                            repository = repository,
                            sessionManager = sessionManager,
                            onBubblesVisibilityChange = { visible -> SocialDeskService.setBubblesVisible(context, visible) },
                            onBack = {
                                tasks = taskQueue.getAll()
                                profileStates = profiles.associate { it.id to taskCoordinator.getState(it.id) }
                                screen = DeskScreen.DASHBOARD
                            }
                        )
                    }
                }
            }
        }
    }

    if (clearTarget != null) {
        val target = clearTarget
        AlertDialog(
            onDismissRequest = { clearTarget = null },
            title = { Text("Effacer les données de ${target?.name} ?") },
            text = {
                Text("Les cookies et données de site de ce profil seront effacés. Cette opération ne peut pas être annulée.")
            },
            confirmButton = {
                TextButton(onClick = {
                    if (target != null) {
                        sessionManager.closeProfile(target.id)
                        GeckoRuntimeHolder.get(context).storageController
                            .clearDataForSessionContext(target.id)
                        taskCoordinator.setState(target.id, ProfileWorkState.READY)
                        profiles = repository.getProfiles()
                    }
                    clearTarget = null
                }) { Text("Effacer") }
            },
            dismissButton = {
                TextButton(onClick = { clearTarget = null }) { Text("Annuler") }
            }
        )
    }
}

@Composable
private fun DashboardScreen(
    modifier: Modifier,
    profiles: List<SocialProfile>,
    sessionManager: GeckoSessionManager,
    taskCoordinator: ProfileTaskCoordinator,
    tasks: List<PrSocialTask>,
    profileStates: Map<String, ProfileWorkState>,
    availableMoney: String,
    onMoneyChange: (String) -> Unit,
    taskDraft: String,
    onTaskDraftChange: (String) -> Unit,
    onImportTasks: () -> Unit,
    onTaskStatus: (String, TaskStatus) -> Unit,
    onOpenPlatformVerification: (String) -> Unit,
    onOpen: (SocialProfile) -> Unit,
    onToggleProfile: (SocialProfile) -> Unit,
    onClear: (SocialProfile) -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(Color(0xFF090D18)).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(Modifier.padding(top = 18.dp)) {
                Text("Centre de contrôle", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Dix espaces de navigation indépendants. Un seul navigateur affiché.",
                    color = Color(0xFF9BA8C3),
                    fontSize = 13.sp
                )
            }
        }

        item {
            val completedTasks = tasks.filter { it.status == TaskStatus.COMPLETED }
            val completedTotal = completedTasks.size
            val queuedTotal = tasks.count {
                it.status == TaskStatus.QUEUED || it.status == TaskStatus.ASSIGNED ||
                    it.status == TaskStatus.REVIEW_REQUIRED
            }
            val inProgressTotal = tasks.count { it.status == TaskStatus.IN_PROGRESS }
            val verificationTotal = tasks.count { it.status == TaskStatus.AWAITING_VERIFICATION }
            val activeProfiles = profileStates.count { it.value == ProfileWorkState.SESSION_OPEN }
            val earnedUsd = completedTasks.sumOf { it.rewardUsd }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF171F33)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("PROFILS ACTIFS", activeProfiles.toString(), "sur 10", Modifier.weight(1f))
                        MetricCard("TÂCHES VALIDÉES", completedTotal.toString(), "confirmation PR.SOCIAL", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("À TRAITER", queuedTotal.toString(), "dans les files", Modifier.weight(1f))
                        MetricCard("EN COURS", inProgressTotal.toString(), "action utilisateur", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("EN VÉRIFICATION", verificationTotal.toString(), "en attente PR.SOCIAL", Modifier.weight(1f))
                        MetricCard("PROFILS", "10", "b1 → b10", Modifier.weight(1f))
                    }
                    val progressBase = tasks.count { it.status != TaskStatus.SKIPPED && it.status != TaskStatus.FAILED }
                    val progress = if (progressBase == 0) 0f else completedTotal.toFloat() / progressBase.toFloat()
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("AVANCEMENT GLOBAL", color = Color(0xFF9BA8C3), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text((progress * 100).toInt().toString() + " %", color = Color(0xFF38C8D8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = progress,
                            modifier = Modifier.fillMaxWidth(),
                            color = Color(0xFF38C8D8),
                            trackColor = Color(0xFF293449)
                        )
                    }
                    Surface(
                        color = Color(0xFF102C2B),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("RÉCOMPENSES VALIDÉES", color = Color(0xFF9BA8C3), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "$" + String.format(java.util.Locale.US, "%.4f", earnedUsd),
                                color = Color(0xFF5FE0B0), fontSize = 22.sp, fontWeight = FontWeight.Black
                            )
                            Text("Somme des récompenses importées pour les tâches confirmées. Ce n'est pas le solde du portefeuille.",
                                color = Color(0xFF9BA8C3), fontSize = 10.sp)
                        }
                    }
                    Text("ARGENT DISPONIBLE", color = Color(0xFF9BA8C3), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = availableMoney,
                        onValueChange = onMoneyChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Solde disponible (saisie manuelle)") },
                        placeholder = { Text("0.00") }
                    )
                    Text("La synchronisation du portefeuille PR.SOCIAL n'est pas encore connectée.",
                        color = Color(0xFF9BA8C3), fontSize = 10.sp)
                }
            }
        }

        item {
            Text("Lance chaque profil individuellement depuis sa carte. La bulle flottante suit le profil lancé.", color = Color(0xFF9BA8C3), fontSize = 11.sp)
        }

        item {
            TaskInboxCard(
                tasks = tasks,
                draft = taskDraft,
                onDraftChange = onTaskDraftChange,
                onImport = onImportTasks,
                onTaskStatus = onTaskStatus,
                onOpenPlatformVerification = onOpenPlatformVerification
            )
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("TES PROFILS", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.weight(1f))
                Text("${profiles.size}/10", color = Color(0xFF38C8D8), fontSize = 12.sp)
            }
        }

        items(profiles, key = { it.id }) { profile ->
            val state = profileStates[profile.id] ?: taskCoordinator.getState(profile.id)
            val isOpen = sessionManager.isOpen(profile.id)
            val profileTasks = tasks.filter { it.assignedProfileId == profile.id }
            val completedCount = profileTasks.count { it.status == TaskStatus.COMPLETED }
            val waitingCount = profileTasks.count { it.status == TaskStatus.AWAITING_VERIFICATION }
            val pendingCount = profileTasks.count {
                it.status == TaskStatus.REVIEW_REQUIRED || it.status == TaskStatus.ASSIGNED ||
                    it.status == TaskStatus.QUEUED
            }
            val earned = profileTasks.filter { it.status == TaskStatus.COMPLETED }.sumOf { it.rewardUsd }
            ProfileCard(
                profile = profile,
                isOpen = isOpen,
                state = state,
                completedCount = completedCount,
                pendingCount = pendingCount,
                waitingCount = waitingCount,
                earnedUsd = earned,
                onOpen = { onOpen(profile) },
                onTogglePause = { onToggleProfile(profile) },
                onClear = { onClear(profile) }
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("Journal récent", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    val logs = taskCoordinator.getLogs().take(5)
                    if (logs.isEmpty()) {
                        Text("Aucune activité enregistrée.", color = Color(0xFF9BA8C3), fontSize = 12.sp)
                    } else {
                        logs.forEach {
                            Text(it.substringAfter("·").trim(), color = Color(0xFFB8C3D8), fontSize = 11.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}


@Composable
private fun TaskInboxCard(
    tasks: List<PrSocialTask>,
    draft: String,
    onDraftChange: (String) -> Unit,
    onImport: () -> Unit,
    onTaskStatus: (String, TaskStatus) -> Unit,
    onOpenPlatformVerification: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF171F33)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("BOÎTE DE TÂCHES PR.SOCIAL", fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            Text(
                "Colle les consignes copiées depuis PR.SOCIAL. SocialDesk extrait le type, le lien, le compte cible et la récompense, puis les répartit dans les files des profils.",
                color = Color(0xFF9BA8C3),
                fontSize = 11.sp
            )
            Text(
                "Les plafonds horaires et la disponibilité sont fixés par PR.SOCIAL. Utilise uniquement ton compte social authentique associé ; l'application ne contourne pas les limites et n'effectue pas les actions à ta place.",
                color = Color(0xFFFFC36A),
                fontSize = 10.sp
            )
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 6,
                label = { Text("Une consigne par ligne") },
                placeholder = { Text("Ex. Voir cette publication https://www.instagram.com/p/...") }
            )
            Button(
                onClick = onImport,
                enabled = draft.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7566F5))
            ) { Text("Analyser et répartir les tâches") }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("FILE", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("${tasks.size} tâche(s)", color = Color(0xFF38C8D8), fontSize = 11.sp)
            }
            if (tasks.isEmpty()) {
                Text("Aucune tâche importée.", color = Color(0xFF9BA8C3), fontSize = 12.sp)
            } else {
                tasks.takeLast(12).reversed().forEach { task ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF101827)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(task.kind, color = Color(0xFFB8AEFF), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Spacer(Modifier.weight(1f))
                                Text(task.assignedProfileId ?: "Non attribuée", color = Color(0xFF38C8D8), fontSize = 10.sp)
                            }
                            Text(task.title, fontSize = 12.sp, maxLines = 3)
                            if (task.requiresProof) {
                                Text("Preuve demandée par la tâche", color = Color(0xFFFFC36A), fontSize = 10.sp)
                            }
                            if (task.note.isNotBlank()) {
                                Text(task.note, color = Color(0xFF9BA8C3), fontSize = 10.sp, maxLines = 3)
                            }
                            if (task.targetLabel != null) {
                                Text(task.targetLabel, color = Color(0xFFB8AEFF), fontSize = 10.sp)
                            }
                            if (task.rewardUsd > 0.0) {
                                Text(
                                    "Récompense : $" + String.format(java.util.Locale.US, "%.4f", task.rewardUsd),
                                    color = Color(0xFF5FE0B0), fontSize = 10.sp
                                )
                            }
                            Text(
                                when (task.status) {
                                    TaskStatus.QUEUED -> "Dans la file"
                                    TaskStatus.ASSIGNED -> "Attribuée"
                                    TaskStatus.REVIEW_REQUIRED -> "Prête à commencer"
                                    TaskStatus.IN_PROGRESS -> "En cours · action utilisateur"
                                    TaskStatus.AWAITING_VERIFICATION -> "En vérification PR.SOCIAL"
                                    TaskStatus.COMPLETED -> "Validée"
                                    TaskStatus.SKIPPED -> "Ignorée"
                                    TaskStatus.FAILED -> "Échec"
                                },
                                color = when (task.status) {
                                    TaskStatus.COMPLETED -> Color(0xFF5FE0B0)
                                    TaskStatus.AWAITING_VERIFICATION -> Color(0xFFB8AEFF)
                                    TaskStatus.FAILED -> Color(0xFFFF8585)
                                    else -> Color(0xFFFFC36A)
                                },
                                fontSize = 10.sp
                            )
                            if (task.targetUrl != null) {
                                Text(task.targetUrl, color = Color(0xFF9BA8C3), fontSize = 9.sp, maxLines = 1)
                            }
                            if (task.status == TaskStatus.AWAITING_VERIFICATION && task.assignedProfileId != null) {
                                OutlinedButton(
                                    onClick = { onOpenPlatformVerification(task.assignedProfileId) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Ouvrir Mes tâches PR.SOCIAL") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (task.status == TaskStatus.REVIEW_REQUIRED || task.status == TaskStatus.QUEUED) {
                                    OutlinedButton(
                                        onClick = { onTaskStatus(task.id, TaskStatus.IN_PROGRESS) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Prendre en charge", fontSize = 10.sp) }
                                }
                                if (task.status == TaskStatus.IN_PROGRESS) {
                                    Button(
                                        onClick = { onTaskStatus(task.id, TaskStatus.AWAITING_VERIFICATION) },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB87525))
                                    ) { Text("Action effectuée · vérifier", fontSize = 10.sp) }
                                }
                                if (task.status == TaskStatus.AWAITING_VERIFICATION) {
                                    Button(
                                        onClick = { onTaskStatus(task.id, TaskStatus.COMPLETED) },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF248A6A))
                                    ) { Text("PR.SOCIAL a validé", fontSize = 10.sp) }
                                }
                                if (task.status != TaskStatus.COMPLETED) {
                                    TextButton(onClick = { onTaskStatus(task.id, TaskStatus.SKIPPED) }) {
                                        Text("Ignorer", fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Text(
                "Cycle : ouvrir la tâche → effectuer l'action manuellement → revenir sur PR.SOCIAL et demander sa vérification → confirmer ici uniquement après validation affichée par PR.SOCIAL. La tâche suivante ne démarre qu'après cette confirmation.",
                color = Color(0xFF9BA8C3),
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, detail: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color(0xFF171F33)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(label, color = Color(0xFF9BA8C3), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(value, fontSize = 23.sp, fontWeight = FontWeight.Black)
            Text(detail, color = Color(0xFF38C8D8), fontSize = 10.sp)
        }
    }
}

@Composable
private fun ProfileCard(
    profile: SocialProfile,
    isOpen: Boolean,
    state: ProfileWorkState,
    completedCount: Int,
    pendingCount: Int,
    waitingCount: Int,
    earnedUsd: Double,
    onOpen: () -> Unit,
    onTogglePause: () -> Unit,
    onClear: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF141B2B)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = Color(0xFF29264D),
                    shape = RoundedCornerShape(11.dp)
                ) {
                    Text(profile.name.uppercase(), Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = Color(0xFFB8AEFF), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    if (isOpen) "SESSION OUVERTE" else state.name,
                    color = if (isOpen) Color(0xFF5FE0B0) else Color(0xFF9BA8C3),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("$completedCount validées", color = Color(0xFF5FE0B0), fontSize = 11.sp)
                Text("$pendingCount à faire", color = Color(0xFFFFC36A), fontSize = 11.sp)
                Text("$waitingCount à vérifier", color = Color(0xFFB8AEFF), fontSize = 11.sp)
            }
            Text(
                "Récompenses validées : $" + String.format(java.util.Locale.US, "%.4f", earnedUsd),
                color = Color(0xFF5FE0B0), fontSize = 11.sp
            )
            Text(profile.lastUrl, color = Color(0xFF9BA8C3), fontSize = 11.sp, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7566F5))
                ) { Text("Lancer le profil") }
                OutlinedButton(onClick = onTogglePause) {
                    Text(if (state == ProfileWorkState.PAUSED) "▶ Play" else "Ⅱ Pause")
                }
            }
            OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) { Text("Effacer données") }
        }
    }
}

@Composable
private fun BrowserScreen(
    modifier: Modifier,
    profile: SocialProfile,
    repository: ProfileRepository,
    sessionManager: GeckoSessionManager,
    onBubblesVisibilityChange: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val session: GeckoSession = remember(profile.id) { sessionManager.getOrCreate(profile) }
    var address by remember(profile.id) { mutableStateOf(profile.lastUrl) }
    var bubblesVisible by remember {
        mutableStateOf(context.getSharedPreferences("socialdesk_runtime", android.content.Context.MODE_PRIVATE).getBoolean("bubbles_visible", true))
    }

    Column(modifier.fillMaxSize().background(Color(0xFF090D18))) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("SocialDesk Browser", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(profile.name.uppercase(), color = Color(0xFF38C8D8), fontSize = 10.sp)
            }
            Text("Bulle flottante", color = Color(0xFF9BA8C3), fontSize = 11.sp)
            Switch(checked = bubblesVisible, onCheckedChange = { visible ->
                bubblesVisible = visible
                onBubblesVisibilityChange(visible)
            })
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("Adresse web") }
            )
            Button(onClick = {
                val raw = address.trim()
                val normalized = if (raw.startsWith("https://", true) || raw.startsWith("http://", true)) raw
                    else "https://$raw"
                address = normalized
                repository.saveLastUrl(profile.id, normalized)
                sessionManager.load(profile, normalized)
            }) { Text("Aller") }
        }
        AndroidView(
            modifier = Modifier.fillMaxSize().weight(1f),
            factory = { viewContext ->
                org.mozilla.geckoview.GeckoView(viewContext).also { it.setSession(session) }
            },
            update = { view ->
                if (view.getSession() !== session) {
                    view.releaseSession()
                    view.setSession(session)
                }
            },
            onRelease = { view -> view.releaseSession() }
        )
    }
}
