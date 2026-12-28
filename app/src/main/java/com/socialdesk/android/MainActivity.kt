package com.socialdesk.android

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
                                    KonohaBadge(size = 32)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("SocialDesk · Konoha", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        Text(
                                            appState.statusText.value,
                                            fontSize = 10.sp,
                                            color = ChakraBlue,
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
                        NavigationBar(containerColor = NightSurface.copy(alpha = 0.95f)) {
                            NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Text("👤") }, label = { Text("Ninjas") })
                            NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Text("📜") }, label = { Text("Parchemin") })
                            NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Text("⚡") }, label = { Text("Chakra") })
                            NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 }, icon = { Text("🌐") }, label = { Text("Sentinelle") })
                        }
                    }
                ) { padding ->
                    Box(Modifier.padding(padding).fillMaxSize()) {
                        when (selectedTab) {
                            0 -> ProfilesTab(appState, manager, newProfileName, { newProfileName = it }, { appState.addProfile(newProfileName); newProfileName = "" }, { p -> renameTarget = p; renameValue = p.name })
                            1 -> DashboardTab(appState)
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
    newProfileName: String,
    onNewProfileNameChange: (String) -> Unit,
    onAddProfile: () -> Unit,
    onRename: (SocialProfile) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        OutlinedButton(onClick = { if (appState.currentProfileId.value == profile.id) manager.stopAll(); appState.removeProfile(profile.id) }, contentPadding = PaddingValues(vertical = 6.dp)) { Text("🗑️", fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTab(appState: AppState) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = NinjaShape, colors = CardDefaults.cardColors(containerColor = NarutoOrangeDeep)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        KonohaBadge(size = 26)
                        Spacer(Modifier.width(8.dp))
                        Text("📜 Parchemin global", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        GlobalStat("Solde", "$" + "%.2f".format(appState.globalBalance), ChakraYellow)
                        GlobalStat("Validées", appState.globalValidated.toString(), ChakraGreen)
                        GlobalStat("En vérif.", appState.globalVerifying.toString(), ChakraBlue)
                        GlobalStat("Rejetées", appState.globalRejected.toString(), Color(0xFFFFCDD2))
                    }
                    Text("Gain aujourd'hui : $${"%.2f".format(appState.globalTodayGain)}", fontSize = 12.sp, color = Color.White.copy(alpha = 0.9f))
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = NinjaShape, colors = CardDefaults.cardColors(containerColor = NightSurfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AkatsukiCloud(size = 22)
                        Spacer(Modifier.width(8.dp))
                        Text("🛡️ Protection maximale", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NarutoOrange)
                    }
                    Text("• GeckoView fingerprintingProtection", fontSize = 11.sp, color = TextSecondary)
                    Text("• User-Agent unique par ninja", fontSize = 11.sp, color = TextSecondary)
                    Text("• Bruit Canvas / WebGL / Audio par ninja", fontSize = 11.sp, color = TextSecondary)
                    Text("• WebRTC & battery bloqués", fontSize = 11.sp, color = TextSecondary)
                    Text("• hardwareConcurrency + screen uniques", fontSize = 11.sp, color = TextSecondary)
                    Text("• Cookies + localStorage isolés par contextId", fontSize = 11.sp, color = TextSecondary)
                }
            }
        }

        item { Text("📋 Statistiques par ninja", fontWeight = FontWeight.Bold, fontSize = 15.sp) }

        items(appState.profiles, key = { "dash_" + it.id }) { profile ->
            val st = appState.getStats(profile.id)
            Card(modifier = Modifier.fillMaxWidth(), shape = NinjaShape, colors = CardDefaults.cardColors(containerColor = NightSurface)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(profile.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("$${"%.2f".format(st.balance)}", color = ChakraGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("✅ ${st.validated}", fontSize = 11.sp)
                        Text("⏳ ${st.verifying}", fontSize = 11.sp)
                        Text("❌ ${st.rejected}", fontSize = 11.sp)
                        Text("🎯 ${st.tasksDoneTotal}", fontSize = 11.sp)
                    }
                }
            }
        }

        item { Text("📝 Journal récent", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        items(appState.logs.take(20)) { log ->
            Text(text = log, fontSize = 11.sp, color = TextSecondary)
        }
    }
}

@Composable
private fun SystemTab(samples: List<SystemSample>) {
    val ramSamples = samples.map { it.appRamMb }
    val cpuSamples = samples.map { if (it.cpuPercent < 0) 0f else it.cpuPercent }
    val gpuSamples = samples.map { if (it.gpuPercent < 0) 0f else it.gpuPercent }

    val last = samples.lastOrNull()
    val maxRam = 1024f
    val lastCpu = last?.cpuPercent ?: -1f
    val lastGpu = last?.gpuPercent ?: -1f

    LazyColumn(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = NinjaShape, colors = CardDefaults.cardColors(containerColor = NightSurfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PulsingChakra(size = 26, color = ChakraBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("⚡ Chakra · Consommation live", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ChakraBlue)
                    }
                    MetricsGraph(
                        samples = ramSamples,
                        max = maxRam,
                        label = "RAM (app) — MB",
                        valueText = last?.let { "${it.appRamMb.toInt()} MB" } ?: "—",
                        color = NarutoOrange
                    )
                    MetricsGraph(
                        samples = cpuSamples,
                        max = 100f,
                        label = "CPU — %",
                        valueText = if (lastCpu < 0) "N/A" else "${lastCpu.toInt()}%",
                        color = ChakraBlue
                    )
                    MetricsGraph(
                        samples = gpuSamples,
                        max = 100f,
                        label = "GPU — %",
                        valueText = if (lastGpu < 0) "N/A (accès restreint)" else "${lastGpu.toInt()}%",
                        color = ChakraYellow
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = NinjaShape, colors = CardDefaults.cardColors(containerColor = NightSurfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("📊 Détails système", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("RAM app : ${last?.appRamMb?.toInt() ?: 0} MB", fontSize = 12.sp, color = TextSecondary)
                    Text("RAM libre : ${last?.availRamMb?.toInt() ?: 0} MB / ${last?.totalRamMb?.toInt() ?: 0} MB", fontSize = 12.sp, color = TextSecondary)
                    Text("Échantillons : ${samples.size} (2 s d'intervalle)", fontSize = 12.sp, color = TextSecondary)
                    Text("Note GPU : Android ne l'expose pas officiellement. On lit /sys/class/kgsl ou mali. Si N/A, ton appareil ne donne pas accès.", fontSize = 11.sp, color = TextSecondary)
                }
            }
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
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            PulsingChakra(size = 80, color = NarutoOrange)
            Spacer(Modifier.height(12.dp))
            Text("🌐 Sentinelle fermée", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Ouvre un ninja dans l'onglet Ninjas pour te connecter à pr.social et Instagram.", fontSize = 13.sp, color = TextSecondary)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { manager.startOrResumeCurrent() }, colors = ButtonDefaults.buttonColors(containerColor = NarutoOrange)) {
                Text("▶ Démarrer l'automatisation")
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KonohaBadge(size = 22)
                Spacer(Modifier.width(6.dp))
                Text(activeProfile?.name ?: "Sentinelle", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { manager.startOrResumeCurrent() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), colors = ButtonDefaults.buttonColors(containerColor = NarutoOrange)) { Text("▶", fontSize = 14.sp) }
                OutlinedButton(onClick = { manager.togglePause() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) { Text(if (appState.isPaused.value) "▶" else "⏸", fontSize = 14.sp) }
                OutlinedButton(onClick = { manager.stopAll() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) { Text("⏹", fontSize = 14.sp) }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = address, onValueChange = onAddressChange, modifier = Modifier.weight(1f), singleLine = true, label = { Text("URL") })
            Button(onClick = {
                val v = address.trim()
                val url = if (v.startsWith("http://") || v.startsWith("https://")) v else "https://$v"
                activeSession.loadUri(url)
            }, colors = ButtonDefaults.buttonColors(containerColor = ChakraBlueDeep)) { Text("Aller") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { activeSession.goBack() }) { Text("←") }
            OutlinedButton(onClick = { activeSession.goForward() }) { Text("→") }
            OutlinedButton(onClick = { activeSession.reload() }) { Text("↻") }
            Text(appState.statusText.value, fontSize = 11.sp, color = ChakraBlue, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).align(Alignment.CenterVertically))
        }

        AndroidView(modifier = Modifier.fillMaxWidth().weight(1f), factory = { ctx ->
            GeckoView(ctx).also { view -> activeSession.let { view.setSession(it) } }
        }, update = { view ->
            if (view.getSession() !== activeSession) {
                view.releaseSession()
                view.setSession(activeSession)
            }
        })
    }
}
