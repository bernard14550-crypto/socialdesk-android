package com.socialdesk.android

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

private object GeckoRuntimeHolder {
    @Volatile private var instance: GeckoRuntime? = null
    @Volatile private var extensionInstalled: Boolean = false

    fun get(context: android.content.Context): GeckoRuntime =
        instance ?: synchronized(this) {
            instance ?: run {
                val runtimeSettings = GeckoRuntimeSettings.Builder().build()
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

private val SocialDeskColors = darkColorScheme(
    primary = Color(0xFF4F8EF7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E3A5F),
    secondary = Color(0xFF00D1B2),
    tertiary = Color(0xFFFFB74D),
    background = Color(0xFF0E1116),
    surface = Color(0xFF161B22),
    surfaceVariant = Color(0xFF1F2630),
    onSurface = Color(0xFFE6EDF3),
    onSurfaceVariant = Color(0xFF9DA7B3),
    error = Color(0xFFFF5252)
)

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
    val runtime = remember { GeckoRuntimeHolder.get(context) }
    val appState = remember { AppState(context) }

    var activeSession by remember { mutableStateOf<GeckoSession?>(null) }
    var activeProfile by remember { mutableStateOf<SocialProfile?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var address by remember { mutableStateOf("https://pr.social/tasks") }
    var renameTarget by remember { mutableStateOf<SocialProfile?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var newProfileName by remember { mutableStateOf("") }

    val manager = remember {
        BatchAutomationManager(context, runtime, appState) { session, profile ->
            activeSession = session
            activeProfile = profile
            if (session != null) selectedTab = 2
        }
    }

    MaterialTheme(colorScheme = SocialDeskColors) {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text("SocialDesk Pro", fontWeight = FontWeight.Bold)
                                Text(
                                    text = appState.statusText.value,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            if (appState.isRunning.value) {
                                TextButton(onClick = {
                                    if (appState.isPaused.value) manager.startOrResumeCurrent()
                                    else manager.togglePause()
                                }) {
                                    Text(if (appState.isPaused.value) "▶" else "⏸", fontSize = 18.sp)
                                }
                                TextButton(onClick = { manager.stopAll() }) {
                                    Text("⏹", fontSize = 18.sp)
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Text("👤") },
                            label = { Text("Profils") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Text("📊") },
                            label = { Text("Dashboard") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = { Text("🌐") },
                            label = { Text("Navigateur") }
                        )
                    }
                }
            ) { padding ->
                Box(Modifier.padding(padding).fillMaxSize()) {
                    when (selectedTab) {
                        0 -> ProfilesTab(
                            appState = appState,
                            manager = manager,
                            newProfileName = newProfileName,
                            onNewProfileNameChange = { newProfileName = it },
                            onAddProfile = {
                                appState.addProfile(newProfileName)
                                newProfileName = ""
                            },
                            onRename = { p ->
                                renameTarget = p
                                renameValue = p.name
                            }
                        )
                        1 -> DashboardTab(appState = appState)
                        else -> BrowserTab(
                            appState = appState,
                            manager = manager,
                            activeSession = activeSession,
                            activeProfile = activeProfile,
                            address = address,
                            onAddressChange = { address = it }
                        )
                    }
                }
            }

            // Bulle flottante toujours au-dessus
            if (appState.isRunning.value || appState.currentProfileId.value != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 84.dp)
                ) {
                    AutomationFloatingBubble(
                        appState = appState,
                        onPlay = { manager.startOrResumeCurrent() },
                        onTogglePause = { manager.togglePause() },
                        onStop = { manager.stopAll() },
                        onOpenDashboard = { selectedTab = 1 }
                    )
                }
            }
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Renommer le profil") },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    singleLine = true,
                    label = { Text("Nouveau nom") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    renameTarget?.let { appState.renameProfile(it.id, renameValue) }
                    renameTarget = null
                }) { Text("Enregistrer") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Annuler") }
            }
        )
    }
}

@Composable
private fun ProfilesTab(
    appState: AppState,
    manager: BatchAutomationManager,
    newProfileName: String,
    onNewProfileNameChange: (String) -> Unit,
    onAddProfile: () -> Unit,
    onRename: (SocialProfile) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "🤖 Automatisation Multi-Profils",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "Mode séquentiel : lance les profils cochés 1 par 1 avec des sessions isolées.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { manager.runBatchSequential() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("▶ Batch (1 par 1)")
                        }
                        OutlinedButton(
                            onClick = { manager.togglePause() },
                            enabled = appState.isRunning.value
                        ) {
                            Text(if (appState.isPaused.value) "▶ Reprendre" else "⏸ Pause")
                        }
                        OutlinedButton(
                            onClick = { manager.stopAll() },
                            enabled = appState.isRunning.value
                        ) {
                            Text("⏹")
                        }
                    }
                    if (appState.batchMode.value) {
                        Text(
                            "Progression : Profil ${appState.batchIndex.value}/${appState.batchTotal.value}",
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tâches / profil : ${appState.tasksPerProfile.value}", fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(onClick = {
                                if (appState.tasksPerProfile.value > 1) appState.tasksPerProfile.value--
                            }) { Text("-") }
                            OutlinedButton(onClick = {
                                if (appState.tasksPerProfile.value < 50) appState.tasksPerProfile.value++
                            }) { Text("+") }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Délai entre profils : ${appState.delayBetweenProfilesSec.value}s", fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(onClick = {
                                if (appState.delayBetweenProfilesSec.value > 5) appState.delayBetweenProfilesSec.value -= 5
                            }) { Text("-5s") }
                            OutlinedButton(onClick = {
                                if (appState.delayBetweenProfilesSec.value < 300) appState.delayBetweenProfilesSec.value += 5
                            }) { Text("+5s") }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newProfileName,
                    onValueChange = onNewProfileNameChange,
                    label = { Text("Nouveau profil") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = onAddProfile) { Text("➕") }
            }
        }

        items(appState.profiles, key = { it.id }) { profile ->
            val st = appState.getStats(profile.id)
            val isCurrent = appState.currentProfileId.value == profile.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isCurrent) 2.dp else 0.dp,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(16.dp)
                    ),
                colors = CardDefaults.cardColors(
                    containerColor = if (isCurrent)
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surface
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = profile.enabled,
                                onCheckedChange = { appState.setProfileEnabled(profile.id, it) }
                            )
                            Column {
                                Text(profile.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(
                                    text = st.lastStatus.take(40),
                                    fontSize = 11.sp,
                                    color = if (st.lastStatus.contains("Login", true)) Color(0xFFFFB74D)
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isCurrent) {
                            Text(
                                "● ACTIF",
                                color = Color(0xFF00E676),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("💵 $${"%.2f".format(st.balance)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                        Text("✅ ${st.validated}", fontSize = 12.sp)
                        Text("⏳ ${st.verifying}", fontSize = 12.sp)
                        Text("❌ ${st.rejected}", fontSize = 12.sp)
                        Text("🎯 ${st.tasksDoneTotal}", fontSize = 12.sp, color = MaterialTheme.colorScheme.tertiary)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { manager.openProfileForManualBrowse(profile) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) { Text("Ouvrir", fontSize = 12.sp) }
                        Button(
                            onClick = { manager.startSingleProfileAutomation(profile) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) { Text("▶ Seul", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { onRename(profile) },
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) { Text("✏️", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = {
                                if (appState.currentProfileId.value == profile.id) manager.stopAll()
                                appState.removeProfile(profile.id)
                            },
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) { Text("🗑️", fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTab(appState: AppState) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("📊 Tableau de bord global", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        GlobalStat("Solde total", "$" + "%.2f".format(appState.globalBalance), MaterialTheme.colorScheme.secondary)
                        GlobalStat("Validées", appState.globalValidated.toString(), Color(0xFF00E676))
                        GlobalStat("En vérif.", appState.globalVerifying.toString(), Color(0xFFFFB74D))
                        GlobalStat("Rejetées", appState.globalRejected.toString(), Color(0xFFFF5252))
                    }
                    Text(
                        "Gain aujourd'hui : $${"%.2f".format(appState.globalTodayGain)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("⚡ État actuel", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Statut : ${appState.statusText.value}", fontSize = 12.sp)
                    if (appState.batchMode.value) {
                        Text(
                            "Batch : profil ${appState.batchIndex.value}/${appState.batchTotal.value}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        item {
            Text("📋 Statistiques par profil", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        items(appState.profiles, key = { "dash_" + it.id }) { profile ->
            val st = appState.getStats(profile.id)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(profile.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            "$${"%.2f".format(st.balance)}",
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("✅ ${st.validated}", fontSize = 11.sp)
                        Text("⏳ ${st.verifying}", fontSize = 11.sp)
                        Text("❌ ${st.rejected}", fontSize = 11.sp)
                        Text("🎯 ${st.tasksDoneTotal}", fontSize = 11.sp)
                    }
                }
            }
        }

        item {
            Text("📝 Journal récent", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        items(appState.logs.take(20)) { log ->
            Text(
                text = log,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GlobalStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
    }
}

@Composable
private fun BrowserTab(
    appState: AppState,
    manager: BatchAutomationManager,
    activeSession: GeckoSession?,
    activeProfile: SocialProfile?,
    address: String,
    onAddressChange: (String) -> Unit
) {
    if (activeSession == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🌐 Aucun navigateur ouvert", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Ouvre un profil dans l'onglet Profils pour te connecter à pr.social et Instagram.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = { manager.startOrResumeCurrent() }) {
                Text("▶ Démarrer l'automatisation")
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = activeProfile?.name ?: "Navigateur",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { manager.startOrResumeCurrent() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("▶", fontSize = 14.sp)
                }
                OutlinedButton(onClick = { manager.togglePause() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(if (appState.isPaused.value) "▶" else "⏸", fontSize = 14.sp)
                }
                OutlinedButton(onClick = { manager.stopAll() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("⏹", fontSize = 14.sp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = address,
                onValueChange = onAddressChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("URL") }
            )
            Button(onClick = {
                val v = address.trim()
                val url = if (v.startsWith("http://") || v.startsWith("https://")) v else "https://$v"
                activeSession.loadUri(url)
            }) { Text("Aller") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { activeSession.goBack() }) { Text("←") }
            OutlinedButton(onClick = { activeSession.goForward() }) { Text("→") }
            OutlinedButton(onClick = { activeSession.reload() }) { Text("↻") }
            Text(
                text = appState.statusText.value,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).align(Alignment.CenterVertically)
            )
        }

        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { ctx ->
                GeckoView(ctx).also { view ->
                    activeSession.let { view.setSession(it) }
                }
            },
            update = { view ->
                if (view.getSession() !== activeSession) {
                    view.releaseSession()
                    view.setSession(activeSession)
                }
            }
        )
    }
}
