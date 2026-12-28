package com.socialdesk.android

import android.os.Bundle
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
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
                val builder = GeckoRuntimeSettings.Builder()
                trySetBool(builder, listOf("fingerprintingProtection", "setFingerprintingProtection"), true)
                trySetBool(builder, listOf("fingerprintingProtectionPrivateBrowsing", "setFingerprintingProtectionPrivateBrowsing"), true)
                trySetBool(builder, listOf("remoteDebuggingEnabled", "setRemoteDebuggingEnabled"), false)
                trySetBool(builder, listOf("consoleOutput", "setConsoleOutput"), false)
                trySetBool(builder, listOf("aboutConfigEnabled", "setAboutConfigEnabled"), false)
                trySetBool(builder, listOf("webFontsEnabled", "setWebFontsEnabled"), false)
                trySetBool(builder, listOf("loginAutofillEnabled", "setLoginAutofillEnabled"), false)
                trySetBool(builder, listOf("httpsOnly", "setHttpsOnly"), true)
                trySetBool(builder, listOf("globalPrivacyControl", "setGlobalPrivacyControl"), true)

                val settings = builder.build()
                val cls = settings.javaClass
                for (n in listOf("setFingerprintingProtection", "fingerprintingProtection")) {
                    try { cls.getMethod(n, Boolean::class.javaPrimitiveType).invoke(settings, true); break } catch (_: Throwable) {}
                }

                GeckoRuntime.create(context.applicationContext, settings).also { instance = it }
            }
        }

    private fun trySetBool(target: Any, names: List<String>, value: Boolean) {
        for (n in names) {
            try {
                val m = target.javaClass.getMethod(n, Boolean::class.javaPrimitiveType)
                m.invoke(target, value)
                Log.d("SD-FP", "set $n = $value")
                return
            } catch (_: Throwable) {}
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
        window.statusBarColor = android.graphics.Color.rgb(13, 12, 18)
        window.navigationBarColor = android.graphics.Color.rgb(13, 12, 18)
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
    var selectedTab by remember { mutableIntStateOf(1) }
    var address by remember { mutableStateOf("https://pr.social/tasks") }
    var renameTarget by remember { mutableStateOf<SocialProfile?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var newProfileName by remember { mutableStateOf("") }
    var automationSpeed by remember { mutableStateOf(AutomationSpeed.NORMAL) }

    val samples = remember { mutableStateListOf<SystemSample>() }
    val monitor = remember { SystemMonitor(context) }

    LaunchedEffect(Unit) {
        while (isActive) {
            val s = withContext(Dispatchers.IO) { monitor.sample() }
            samples.add(s)
            if (samples.size > 60) samples.removeAt(0)
            delay(2000)
        }
    }

    val manager = remember {
        BatchAutomationManager(context, runtime, appState) { session, profile ->
            activeSession = session
            activeProfile = profile
            if (session != null) selectedTab = 3
        }
    }

    MaterialTheme(colorScheme = NarutoDarkScheme) {
        Box(Modifier.fillMaxSize()) {
            AnimatedGradientBackground {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        TopAppBar(
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    UchihaMark(size = 32)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("SocialDesk · Uchiha", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        Text(
                                            appState.statusText.value,
                                            fontSize = 11.sp,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            actions = {
                                AkatsukiCloud(size = 22)
                                Spacer(Modifier.width(6.dp))
                                if (appState.isRunning.value) {
                                    TextButton(onClick = {
                                        if (appState.isPaused.value) manager.startOrResumeCurrent()
                                        else manager.togglePause()
                                    }) { Text(if (appState.isPaused.value) "▶" else "⏸", fontSize = 18.sp) }
                                    TextButton(onClick = { manager.stopAll() }) { Text("⏹", fontSize = 18.sp) }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = NightSurface.copy(alpha = 0.95f)
                            )
                        )
                    },
                    bottomBar = {
                        NavigationBar(containerColor = NightSurface.copy(alpha = 0.98f)) {
                            val navColors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AkatsukiRed,
                                selectedTextColor = AkatsukiRed,
                                indicatorColor = Color(0xFF3A2932),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            )
                            NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, colors = navColors, icon = { Text("▦") }, label = { Text("Tableau") })
                            NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, colors = navColors, icon = { Text("👤") }, label = { Text("Ninjas") })
                            NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, colors = navColors, icon = { Text("⚡") }, label = { Text("Système") })
                            NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 }, colors = navColors, icon = { Text("🌐") }, label = { Text("Navigateur") })
                        }
                    }
                ) { padding ->
                    Box(Modifier.padding(padding).fillMaxSize()) {
                        when (selectedTab) {
                            0 -> ProfilesTab(
                                appState = appState,
                                manager = manager,
                                automationSpeed = automationSpeed,
                                onAutomationSpeedChange = { speed ->
                                    automationSpeed = speed
                                    manager.setAutomationSpeed(speed)
                                },
                                newProfileName = newProfileName,
                                onNewProfileNameChange = { newProfileName = it },
                                onAddProfile = { appState.addProfile(newProfileName); newProfileName = "" },
                                onRename = { p -> renameTarget = p; renameValue = p.name }
                            )
                            1 -> DashboardTab(appState, manager, onOpenProfiles = { selectedTab = 0 })
                            2 -> SystemTab(samples)
                            else -> BrowserTab(appState, manager, activeSession, activeProfile, address, { address = it })
                        }
                    }
                }
            }

            if (appState.isRunning.value || appState.currentProfileId.value != null) {
                Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 84.dp)) {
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
            title = { Text("Renommer le ninja") },
            text = {
                OutlinedTextField(value = renameValue, onValueChange = { renameValue = it }, singleLine = true, label = { Text("Nouveau nom") })
            },
            confirmButton = {
                TextButton(onClick = {
                    renameTarget?.let { appState.renameProfile(it.id, renameValue) }
                    renameTarget = null
                }) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Annuler") } }
        )
    }
}

@Composable
private fun ProfilesTab(
    appState: AppState,
    manager: BatchAutomationManager,
    automationSpeed: AutomationSpeed,
    onAutomationSpeedChange: (AutomationSpeed) -> Unit,
    newProfileName: String,
    onNewProfileNameChange: (String) -> Unit,
    onAddProfile: () -> Unit,
    onRename: (SocialProfile) -> Unit
 ) {
    var exportProfile by remember { mutableStateOf<SocialProfile?>(null) }
    var profileFileMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val profile = exportProfile
        if (uri != null && profile != null) {
            try {
                val json = appState.exportProfileJson(profile.id)
                    ?: error("Profil introuvable.")
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                    ?: error("Impossible d'écrire le fichier.")
                profileFileMessage = "Profil « ${profile.name} » exporté."
            } catch (e: Exception) {
                profileFileMessage = "Échec de l'export : ${e.message ?: "erreur inconnue"}"
            }
        }
        exportProfile = null
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Impossible de lire le fichier.")
                val importedName = appState.importProfileJson(json)
                profileFileMessage = "Profil « $importedName » importé. Reconnecte-toi dans ce nouveau profil."
            } catch (e: Exception) {
                profileFileMessage = "Import refusé : ${e.message ?: "fichier invalide"}"
            }
        }
    }
    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/json")) },
                    modifier = Modifier.weight(1f)
                ) { Text("⬆ Importer un profil") }
            }
            profileFileMessage?.let { message ->
                Text(message, color = TextSecondary, fontSize = 11.sp)
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = NightSurfaceVariant),
                shape = NinjaShape
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PulsingChakra(size = 28, color = NarutoOrange)
                        Spacer(Modifier.width(8.dp))
                        Text("Équipe Ninja · Automatisation", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NarutoOrange)
                    }
                    Text("Mode séquentiel : un ninja à la fois, sessions isolées.", fontSize = 12.sp, color = TextSecondary)
                    Text("Vitesse des tentatives techniques", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AutomationSpeed.values().forEach { speed ->
                            FilterChip(
                                selected = automationSpeed == speed,
                                onClick = { onAutomationSpeedChange(speed) },
                                label = { Text(speed.label) },
                                modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AkatsukiRedDeep,
                                    selectedLabelColor = Color.White,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                    Text(
                        "Lent : 2,5 s · Normal : 2 s · Rapide : 1,5 s entre les tentatives sans résultat. Les pauses du site, limites 429, actions et comptes à rebours restent inchangés.",
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { manager.runBatchSequential() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = NarutoOrange)) {
                            Text("🍥 Batch 1 par 1")
                        }
                        OutlinedButton(onClick = { manager.togglePause() }, enabled = appState.isRunning.value) {
                            Text(if (appState.isPaused.value) "▶" else "⏸")
                        }
                        OutlinedButton(onClick = { manager.stopAll() }, enabled = appState.isRunning.value) { Text("⏹") }
                    }
                    if (appState.batchMode.value) {
                        Text("🍥 Mission ${appState.batchIndex.value}/${appState.batchTotal.value}", color = ChakraBlue, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Tâches / ninja : ${appState.tasksPerProfile.value}", fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(onClick = { if (appState.tasksPerProfile.value > 1) appState.tasksPerProfile.value-- }) { Text("-") }
                            OutlinedButton(onClick = { if (appState.tasksPerProfile.value < 50) appState.tasksPerProfile.value++ }) { Text("+") }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Délai : ${appState.delayBetweenProfilesSec.value}s", fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(onClick = { if (appState.delayBetweenProfilesSec.value > 5) appState.delayBetweenProfilesSec.value -= 5 }) { Text("-5s") }
                            OutlinedButton(onClick = { if (appState.delayBetweenProfilesSec.value < 300) appState.delayBetweenProfilesSec.value += 5 }) { Text("+5s") }
                        }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newProfileName, onValueChange = onNewProfileNameChange, label = { Text("Nouveau ninja") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = onAddProfile) { Text("➕") }
            }
        }

        items(appState.profiles, key = { it.id }) { profile ->
            val st = appState.getStats(profile.id)
            val isCurrent = appState.currentProfileId.value == profile.id
            Card(
                modifier = Modifier.fillMaxWidth().border(
                    width = if (isCurrent) 2.dp else 0.dp,
                    color = if (isCurrent) NarutoOrange else Color.Transparent,
                    shape = NinjaShape
                ),
                colors = CardDefaults.cardColors(
                    containerColor = if (isCurrent) NightSurfaceVariant else NightSurface
                ),
                shape = NinjaShape
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = profile.enabled, onCheckedChange = { appState.setProfileEnabled(profile.id, it) })
                            Column {
                                Text(profile.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(st.lastStatus.take(40), fontSize = 11.sp, color = if (st.lastStatus.contains("Login", true)) ChakraYellow else TextSecondary)
                            }
                        }
                        if (isCurrent) SpinningSharingan(size = 26)
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("💵 $${"%.2f".format(st.balance)}", fontSize = 12.sp, color = ChakraGreen)
                        Text("✅ ${st.validated}", fontSize = 12.sp, color = ChakraBlue)
                        Text("⏳ ${st.verifying}", fontSize = 12.sp, color = ChakraYellow)
                        Text("❌ ${st.rejected}", fontSize = 12.sp, color = AkatsukiRed)
                        Text("🎯 ${st.tasksDoneTotal}", fontSize = 12.sp, color = NarutoOrange)
                    }

                    ChakraBar(progress = if (appState.tasksPerProfile.value > 0) st.tasksDoneThisRun.toFloat() / appState.tasksPerProfile.value else 0f)

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { manager.openProfileForManualBrowse(profile) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 6.dp), colors = ButtonDefaults.buttonColors(containerColor = ChakraBlueDeep)) { Text("Ouvrir", fontSize = 12.sp) }
                        Button(onClick = { manager.startSingleProfileAutomation(profile) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(vertical = 6.dp), colors = ButtonDefaults.buttonColors(containerColor = NarutoOrange)) { Text("▶ Seul", fontSize = 12.sp) }
                        OutlinedButton(onClick = { onRename(profile) }, contentPadding = PaddingValues(vertical = 6.dp)) { Text("✏️", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = {
                                exportProfile = profile
                                exportLauncher.launch("${profile.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.json")
                            },
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) { Text("⬇️", fontSize = 12.sp) }
                        OutlinedButton(onClick = { manager.deleteProfile(profile) }, contentPadding = PaddingValues(vertical = 6.dp)) { Text("🗑️", fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTab(
    appState: AppState,
    manager: BatchAutomationManager,
    onOpenProfiles: () -> Unit
) {
    val activeCount = appState.profiles.count { it.enabled }
    val currentStatus = when {
        appState.isRunning.value && appState.isPaused.value -> "En pause"
        appState.batchMode.value -> "Traitement séquentiel"
        appState.isRunning.value -> "En cours"
        else -> "En attente"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.14f), NinjaShape),
                shape = NinjaShape,
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                colors = CardDefaults.cardColors(containerColor = NightSurface.copy(alpha = 0.76f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UchihaMark(size = 48)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("PR.SOCIAL", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text("UCHIHA PROTOCOL", color = TextSecondary, fontSize = 10.sp, letterSpacing = 1.2.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Card(
                        shape = RoundedCornerShape(50),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF203B32))
                    ) {
                        Text(
                            "${appState.profiles.size} COMPTES · $activeCount ACTIFS",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            color = ChakraGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.14f), NinjaShape),
                shape = NinjaShape,
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                colors = CardDefaults.cardColors(containerColor = NightSurfaceVariant.copy(alpha = 0.80f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("PROFILS ACTIFS ($activeCount)", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onOpenProfiles, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                            Text("Voir tout", color = AkatsukiRed, fontSize = 12.sp)
                        }
                    }
                    if (appState.profiles.isEmpty()) {
                        Text("Aucun profil pour le moment.", color = TextSecondary, fontSize = 13.sp)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            appState.profiles.take(5).forEach { profile ->
                                val isCurrent = appState.currentProfileId.value == profile.id
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(66.dp)) {
                                    Box(contentAlignment = Alignment.BottomEnd) {
                                        Box(
                                            modifier = Modifier
                                                .size(58.dp)
                                                .clip(CircleShape)
                                                .background(if (isCurrent) Color(0xFF422A35) else Color(0xFF302D37))
                                                .border(
                                                    width = if (isCurrent) 2.dp else 1.dp,
                                                    color = if (isCurrent) AkatsukiRed else CardOutline,
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                profile.name.trim().take(1).uppercase(),
                                                color = TextPrimary,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Box(
                                            Modifier
                                                .size(13.dp)
                                                .clip(CircleShape)
                                                .background(if (profile.enabled) ChakraGreen else ChakraYellow)
                                                .border(2.dp, NightSurfaceVariant, CircleShape)
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(profile.name, color = TextPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (profile.enabled) "Activé" else "Désactivé",
                                        color = if (profile.enabled) ChakraGreen else TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            if (appState.profiles.size > 5) {
                                Column(
                                    modifier = Modifier.width(66.dp).height(84.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text("+${appState.profiles.size - 5}", color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                    Text("autres", color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.14f), NinjaShape),
                shape = NinjaShape,
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                colors = CardDefaults.cardColors(containerColor = NightSurface.copy(alpha = 0.76f))
            ) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AkatsukiCloud(size = 22)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("ACTIVITÉ DU SYSTÈME", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text("Suivi des sessions", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        Card(
                            shape = RoundedCornerShape(50),
                            colors = CardDefaults.cardColors(
                                containerColor = when {
                                    appState.isRunning.value && appState.isPaused.value -> Color(0xFF413528)
                                    appState.isRunning.value -> Color(0xFF203B32)
                                    else -> Color(0xFF302D37)
                                }
                            )
                        ) {
                            Text(
                                currentStatus,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                color = when {
                                    appState.isPaused.value -> ChakraYellow
                                    appState.isRunning.value -> ChakraGreen
                                    else -> TextSecondary
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        appState.statusText.value,
                        color = TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (appState.batchMode.value && appState.batchTotal.value > 0) {
                        ChakraBar(
                            progress = appState.batchIndex.value.toFloat() / appState.batchTotal.value.toFloat(),
                            height = 5
                        )
                        Text(
                            "Profil ${appState.batchIndex.value} sur ${appState.batchTotal.value}",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tâches par profil : ${appState.tasksPerProfile.value}", color = TextSecondary, fontSize = 12.sp)
                        Text("Intervalle : ${appState.delayBetweenProfilesSec.value} s", color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DashboardMetricCard(
                    label = "SOLDE TOTAL",
                    value = "$" + "%.2f".format(appState.globalBalance),
                    detail = "Tous les profils",
                    accent = ChakraGreen,
                    modifier = Modifier.weight(1f)
                )
                DashboardMetricCard(
                    label = "VALIDATIONS",
                    value = appState.globalValidated.toString(),
                    detail = "${appState.globalVerifying} en vérification",
                    accent = ChakraBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.14f), NinjaShape),
                shape = NinjaShape,
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                colors = CardDefaults.cardColors(containerColor = NightSurfaceVariant.copy(alpha = 0.80f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AkatsukiCloud(size = 20)
                        Spacer(Modifier.width(8.dp))
                        Text("PROTECTION & STOCKAGE", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("Espaces de navigation séparés par profil", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Les cookies et le stockage web restent associés à chaque profil.", color = TextSecondary, fontSize = 12.sp)
                    Text("Profils activés : $activeCount / ${appState.profiles.size}", color = ChakraGreen, fontSize = 12.sp)
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.14f), NinjaShape),
                shape = NinjaShape,
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                colors = CardDefaults.cardColors(containerColor = NightSurface.copy(alpha = 0.76f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("≋", color = AkatsukiRed, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text("ACTIVITÉ RÉCENTE", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text("${appState.logs.size} événements", color = TextSecondary, fontSize = 10.sp)
                    }
                    if (appState.logs.isEmpty()) {
                        Text("Aucune activité enregistrée pour le moment.", color = TextSecondary, fontSize = 13.sp)
                    } else {
                        appState.logs.take(5).forEachIndexed { index, log ->
                            Text(
                                log,
                                color = TextPrimary.copy(alpha = 0.88f),
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (index < appState.logs.take(5).lastIndex) {
                                Divider(color = CardOutline.copy(alpha = 0.7f), thickness = 1.dp)
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (appState.isPaused.value) manager.startOrResumeCurrent()
                        else manager.togglePause()
                    },
                    enabled = appState.isRunning.value,
                    modifier = Modifier.weight(1.2f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AkatsukiRedDeep, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (appState.isPaused.value) "▶  Reprendre" else "Ⅱ  Pause", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { manager.stopAll() },
                    enabled = appState.isRunning.value || appState.currentProfileId.value != null,
                    modifier = Modifier.weight(0.8f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AkatsukiRed)
                ) {
                    Text("■  Arrêter", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun UchihaMark(size: Int) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(shape)
            .background(Color(0xFF38242D))
            .border(1.dp, CardOutline, shape),
        contentAlignment = Alignment.Center
    ) {
        AkatsukiCloud(size = (size * 0.62f).toInt().coerceAtLeast(14))
    }
}

@Composable
private fun DashboardMetricCard(
    label: String,
    value: String,
    detail: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.border(1.dp, CardOutline, NinjaShape),
        shape = NinjaShape,
        colors = CardDefaults.cardColors(containerColor = NightSurface.copy(alpha = 0.97f))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(label, color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text(value, color = TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = accent, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
@Composable
private fun SystemTab(samples: List<SystemSample>) {
    val ramSamples = samples.map { it.appRamMb }
    val cpuSamples = samples.map { it.cpuPercent }
    val gpuSamples = samples.map { it.gpuPercent }
    val last = samples.lastOrNull()
    val lastCpu = last?.cpuPercent ?: -1f
    val lastGpu = last?.gpuPercent ?: -1f
    val ramMax = maxOf(1024f, (ramSamples.maxOrNull() ?: 0f) * 1.2f)
    val usedRam = if (last != null && last.totalRamMb > 0f) last.totalRamMb - last.availRamMb else 0f
    val ramPercent = if (last != null && last.totalRamMb > 0f) (usedRam / last.totalRamMb).coerceIn(0f, 1f) else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(NightSurface).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth().border(1.dp, ChakraBlue.copy(alpha = 0.38f), RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF171B2B))
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(ChakraBlue.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) { Text("⌁", color = ChakraBlue, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("CENTRE DE CONTRÔLE", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Text("Performances en direct", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Surface(shape = RoundedCornerShape(50), color = ChakraGreen.copy(alpha = 0.14f)) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(ChakraGreen))
                                Spacer(Modifier.width(6.dp))
                                Text("LIVE · 2 s", color = ChakraGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text("Surveillance des ressources de l’appareil et de SocialDesk.", color = TextSecondary, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SystemMetricTile(
                            modifier = Modifier.weight(1f),
                            label = "RAM APP",
                            value = last?.let { "${it.appRamMb.toInt()} MB" } ?: "—",
                            detail = "Mémoire utilisée",
                            accent = NarutoOrange,
                            icon = "▤"
                        )
                        SystemMetricTile(
                            modifier = Modifier.weight(1f),
                            label = "CPU",
                            value = if (lastCpu < 0f) "N/A" else "${lastCpu.toInt()}%",
                            detail = "Processeur",
                            accent = ChakraBlue,
                            icon = "⌁"
                        )
                        SystemMetricTile(
                            modifier = Modifier.weight(1f),
                            label = "GPU",
                            value = if (lastGpu < 0f) "N/A" else "${lastGpu.toInt()}%",
                            detail = if (lastGpu < 0f) "Accès limité" else "Graphique",
                            accent = ChakraYellow,
                            icon = "◈"
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth().border(1.dp, CardOutline, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 7.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1C2030))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("MÉMOIRE DE L’APPAREIL", color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Spacer(Modifier.weight(1f))
                        Text(if (last != null) "${ramPercent.times(100).toInt()}% utilisé" else "—", color = NarutoOrange, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(
                        progress = { ramPercent },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape),
                        color = NarutoOrange,
                        trackColor = Color(0xFF353343)
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Utilisée : ${usedRam.toInt()} MB", color = TextPrimary, fontSize = 11.sp)
                        Text("Libre : ${last?.availRamMb?.toInt() ?: 0} MB", color = TextSecondary, fontSize = 11.sp)
                        Text("Total : ${last?.totalRamMb?.toInt() ?: 0} MB", color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }

        item {
            Text("HISTORIQUE DES RESSOURCES", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
        }
        item {
            SystemGraphCard(
                title = "Mémoire vive · RAM",
                subtitle = "Consommation de SocialDesk",
                value = last?.let { "${it.appRamMb.toInt()} MB" } ?: "—",
                samples = ramSamples,
                max = ramMax,
                accent = NarutoOrange,
                unit = "MB"
            )
        }
        item {
            SystemGraphCard(
                title = "Processeur · CPU",
                subtitle = "Charge globale du processeur",
                value = if (lastCpu < 0f) "Indisponible" else "${lastCpu.toInt()}%",
                samples = cpuSamples,
                max = 100f,
                accent = ChakraBlue,
                unit = "%"
            )
        }
        item {
            SystemGraphCard(
                title = "Graphique · GPU",
                subtitle = "Donnée fournie par le pilote Android",
                value = if (lastGpu < 0f) "Accès restreint" else "${lastGpu.toInt()}%",
                samples = gpuSamples,
                max = 100f,
                accent = ChakraYellow,
                unit = "%"
            )
        }
        item {
            Text(
                "Historique : ${samples.size} mesures · intervalle 2 secondes. Android ne donne pas toujours accès à l’utilisation GPU ; dans ce cas, la courbe reste vide plutôt que d’afficher une fausse valeur.",
                color = TextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun SystemMetricTile(
    modifier: Modifier,
    label: String,
    value: String,
    detail: String,
    accent: Color,
    icon: String
) {
    Card(
        modifier = modifier.heightIn(min = 106.dp).border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(17.dp)),
        shape = RoundedCornerShape(17.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF24283A))
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(icon, color = accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(4.dp))
                Text(label, color = TextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Text(value, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text(detail, color = TextSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SystemGraphCard(
    title: String,
    subtitle: String,
    value: String,
    samples: List<Float>,
    max: Float,
    accent: Color,
    unit: String
) {
    Card(
        modifier = Modifier.fillMaxWidth().border(1.dp, accent.copy(alpha = 0.24f), RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 7.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1C2030))
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(subtitle, color = TextSecondary, fontSize = 10.sp)
                }
                Text(value, color = accent, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            }
            MetricsGraph(
                samples = samples,
                max = max,
                label = "TEMPS RÉEL",
                valueText = if (unit == "MB") "MB" else "%",
                color = accent,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

@Composable
private fun GlobalStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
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
            Modifier.fillMaxSize().background(NightSurface).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PulsingChakra(size = 80, color = NarutoOrange)
            Spacer(Modifier.height(12.dp))
            Text("🌐 Sentinelle fermée", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(8.dp))
            Text(
                "Ouvre un ninja dans l'onglet Ninjas pour afficher sa page.",
                fontSize = 14.sp,
                color = TextSecondary
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { manager.startOrResumeCurrent() },
                colors = ButtonDefaults.buttonColors(containerColor = NarutoOrange, contentColor = Color.White)
            ) { Text("▶ Démarrer l'automatisation") }
        }
        return
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF080A12)).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().weight(1f),
            color = Color(0xFF171B29),
            shape = RoundedCornerShape(18.dp),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF68718A))
        ) {
            Column(Modifier.padding(horizontal = 13.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        UchihaMark(size = 34)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(activeProfile?.name ?: "Sentinelle", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            Text("NAVIGATEUR WEB  •  GECKOVIEW", color = Color(0xFFB8C5E5), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Button(
                            onClick = { manager.startOrResumeCurrent() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NarutoOrange, contentColor = Color.White)
                        ) { Text("▶", fontSize = 15.sp) }
                        OutlinedButton(
                            onClick = { manager.togglePause() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) { Text(if (appState.isPaused.value) "▶" else "Ⅱ", fontSize = 15.sp) }
                        OutlinedButton(
                            onClick = { manager.stopAll() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AkatsukiRed)
                        ) { Text("■", fontSize = 15.sp) }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF26334D),
                    shape = RoundedCornerShape(15.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF8CA8E8))
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = address,
                            onValueChange = onAddressChange,
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.Medium),
                            label = { Text("ADRESSE DU SITE", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            leadingIcon = { Text("🌐", fontSize = 15.sp) },
                            shape = RoundedCornerShape(13.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF090D18),
                                unfocusedContainerColor = Color(0xFF090D18),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = ChakraBlue,
                                unfocusedBorderColor = Color(0xFF8A93AA),
                                focusedLabelColor = ChakraBlue,
                                unfocusedLabelColor = Color(0xFFCEC8D8),
                                cursorColor = ChakraBlue
                            )
                        )
                        Button(
                            onClick = {
                                val value = address.trim()
                                val url = if (value.startsWith("http://") || value.startsWith("https://")) value else "https://$value"
                                activeSession.loadUri(url)
                            },
                            contentPadding = PaddingValues(horizontal = 15.dp, vertical = 15.dp),
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ChakraBlueDeep, contentColor = Color.White)
                        ) { Text("Aller", fontWeight = FontWeight.Bold) }
                    }
    
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { activeSession.goBack() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) { Text("← Retour", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = { activeSession.goForward() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) { Text("Suivant →", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = { activeSession.reload() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 11.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ChakraBlue)
                        ) { Text("↻ Actualiser", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                    }
    
                    }
                }

                Text(
                    appState.statusText.value,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE1D9FF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth().weight(3f),
            color = Color(0xFF101522),
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF78849F))
        ) {
            Column(Modifier.fillMaxSize().padding(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("PAGE WEB", color = Color(0xFFE8EDFA), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    Text("GECKOVIEW ACTIF", color = Color(0xFF70D6A1), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                AndroidView(
                    modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(11.dp))
                        .border(1.dp, Color(0xFF59657D), RoundedCornerShape(11.dp)),
                    factory = { ctx -> GeckoView(ctx).also { view -> view.setSession(activeSession) } },
                    update = { view ->
                        if (view.getSession() !== activeSession) {
                            view.releaseSession()
                            view.setSession(activeSession)
                        }
                    }
                )
            }
        }
    }
}
