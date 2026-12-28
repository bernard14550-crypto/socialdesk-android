package com.socialdesk.android

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings

class BatchAutomationManager(
    private val context: Context,
    private val runtime: GeckoRuntime,
    private val appState: AppState,
    private val onActiveSession: (GeckoSession?, SocialProfile?) -> Unit
) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var batchJob: Job? = null
    private var currentSession: GeckoSession? = null
    private var currentController: AutomationController? = null
    private var profileDone: CompletableDeferred<Unit>? = null
    private var lastUrl: String = "https://pr.social/tasks"

    fun openProfileForManualBrowse(profile: SocialProfile) {
        batchJob?.cancel()
        batchJob = null
        scope.launch {
            appState.isRunning.value = false
            appState.isPaused.value = false
            appState.batchMode.value = false
            closeCurrent()
            val session = createSession(profile)
            currentSession = session
            appState.currentProfileId.value = profile.id
            appState.statusText.value = "Connecte-toi puis appuie sur ▶"
            onActiveSession(session, profile)
            delay(800)
            lastUrl = "https://pr.social/tasks"
            session.loadUri(lastUrl)
        }
    }

    fun startSingleProfileAutomation(profile: SocialProfile) {
        batchJob?.cancel()
        batchJob = scope.launch {
            appState.isRunning.value = true
            appState.isPaused.value = false
            appState.batchMode.value = false
            appState.batchTotal.value = 1
            appState.batchIndex.value = 1
            closeCurrent()
            runOneProfileSequential(profile, isBatch = false)
            appState.isRunning.value = false
            appState.isPaused.value = false
            appState.currentProfileId.value = null
            onActiveSession(null, null)
        }
    }

    fun startOrResumeCurrent() {
        val profile = appState.profiles.firstOrNull { it.id == appState.currentProfileId.value }
            ?: appState.profiles.firstOrNull { it.enabled }
            ?: return
        if (currentSession == null) {
            startSingleProfileAutomation(profile)
            return
        }
        val existing = currentController
        if (existing != null) {
            if (appState.isPaused.value) {
                existing.togglePause()
                appState.isPaused.value = false
            }
        } else {
            startControllerOnCurrentSession(profile)
        }
    }

    private fun startControllerOnCurrentSession(profile: SocialProfile) {
        val session = currentSession ?: return
        appState.isRunning.value = true
        appState.isPaused.value = false
        appState.currentProfileId.value = profile.id

        val controller = AutomationController(
            context = context,
            session = session,
            config = AutomationConfig(
                allowFollow = true,
                allowLike = false,
                maxTasksPerRun = appState.tasksPerProfile.value
            ),
            onStatus = { msg ->
                appState.statusText.value = msg
                appState.addLog("[${profile.name}] $msg")
                appState.updateStats(profile.id) {
                    it.copy(lastStatus = msg, lastUpdate = System.currentTimeMillis())
                }
            },
            onStatsUpdate = { json -> applyStatsJson(profile.id, json) },
            onTaskConfirmed = { _ ->
                appState.updateStats(profile.id) {
                    it.copy(
                        tasksDoneTotal = it.tasksDoneTotal + 1,
                        tasksDoneThisRun = it.tasksDoneThisRun + 1,
                        lastUpdate = System.currentTimeMillis()
                    )
                }
            },
            onRunLimitReached = { if (profileDone?.isCompleted == false) profileDone?.complete(Unit) },
            onLoginRequired = {
                appState.updateStats(profile.id) { it.copy(lastStatus = "Login requis") }
                appState.addLog("[${profile.name}] 🔑 Login requis")
                if (profileDone?.isCompleted == false) profileDone?.complete(Unit)
            },
            onUrlChanged = { url -> lastUrl = url }
        )
        currentController = controller
        controller.start(initialUrl = lastUrl)
    }

    fun togglePause() {
        val c = currentController
        if (c != null) {
            val p = c.togglePause()
            appState.isPaused.value = p
        } else if (appState.isRunning.value) {
            appState.isPaused.value = !appState.isPaused.value
        }
    }

    fun stopAll() {
        appState.isRunning.value = false
        appState.isPaused.value = false
        appState.batchMode.value = false
        appState.batchIndex.value = 0
        appState.batchTotal.value = 0
        batchJob?.cancel()
        batchJob = null
        currentController?.stop()
        currentController = null
        closeCurrent()
        appState.currentProfileId.value = null
        appState.statusText.value = "⏹ Arrêté"
        appState.addLog("⏹ Automatisation arrêtée")
        onActiveSession(null, null)
    }

    fun runBatchSequential() {
        val enabled = appState.profiles.filter { it.enabled }
        if (enabled.isEmpty()) {
            appState.addLog("⚠️ Aucun profil activé")
            return
        }
        batchJob?.cancel()
        batchJob = scope.launch {
            appState.isRunning.value = true
            appState.isPaused.value = false
            appState.batchMode.value = true
            appState.batchTotal.value = enabled.size
            appState.batchIndex.value = 0
            closeCurrent()

            for ((index, profile) in enabled.withIndex()) {
                if (!appState.isRunning.value) break
                appState.batchIndex.value = index + 1
                appState.addLog("🚀 Batch ${index + 1}/${enabled.size} : ${profile.name}")
                runOneProfileSequential(profile, isBatch = true)
                if (!appState.isRunning.value) break
                if (index < enabled.lastIndex) {
                    val d = appState.delayBetweenProfilesSec.value.coerceAtLeast(1)
                    appState.statusText.value = "⏳ Pause entre profils (${d}s)..."
                    delay(d * 1000L)
                }
            }

            appState.batchMode.value = false
            appState.isRunning.value = false
            appState.isPaused.value = false
            appState.currentProfileId.value = null
            appState.statusText.value = "✅ Batch terminé"
            appState.addLog("✅ Batch terminé")
            onActiveSession(null, null)
        }
    }

    private suspend fun runOneProfileSequential(profile: SocialProfile, isBatch: Boolean) {
        profileDone = CompletableDeferred()
        closeCurrent()
        appState.updateStats(profile.id) { it.copy(tasksDoneThisRun = 0) }

        val session = createSession(profile)
        currentSession = session
        appState.currentProfileId.value = profile.id
        appState.statusText.value = "Ouverture de ${profile.name}..."
        onActiveSession(session, profile)
        delay(1000)

        lastUrl = "https://pr.social/tasks"
        startControllerOnCurrentSession(profile)
        session.loadUri(lastUrl)

        val timeoutMs = if (isBatch) maxOf(180_000L, appState.tasksPerProfile.value * 90_000L) else Long.MAX_VALUE
        if (timeoutMs < Long.MAX_VALUE) {
            withTimeoutOrNull(timeoutMs) { profileDone?.await() }
        } else {
            profileDone?.await()
        }
        currentController?.stop()
        currentController = null
        closeCurrent()
    }

    // Chaque profil conserve son contexte GeckoView persistant et séparé.
    // On garde l'agent utilisateur réel du moteur : pas d'identité matérielle inventée.
    private fun createSession(profile: SocialProfile): GeckoSession {
        val builder = GeckoSessionSettings.Builder()
            .contextId(profile.id)
            .usePrivateMode(false)
            .useTrackingProtection(true)
        trySetBool(builder, listOf("suspendMediaWhenInactive", "setSuspendMediaWhenInactive"), true)
        trySetBool(builder, listOf("allowJavascript", "setAllowJavascript"), true)
        val session = GeckoSession(builder.build())
        session.open(runtime)
        Log.d("SD-Batch", "Session isolée ouverte pour ${profile.name}")
        return session
    }

    /**
     * Arrête toute session avant d'effacer le contexte du profil.
     * GeckoView expose cette opération comme un appel sans callback : le journal
     * indique que la demande a été envoyée, pas une vérification disque indépendante.
     */
    fun deleteProfile(profile: SocialProfile) {
        val batchIsRunning = appState.batchMode.value && batchJob?.isActive == true
        val deletingActiveProfile = appState.currentProfileId.value == profile.id

        // Ne ferme pas la session d'un autre profil si l'utilisateur supprime un profil inactif.
        if (batchIsRunning || deletingActiveProfile) {
            stopAll()
        }

        try {
            val storageController = runtime.javaClass
                .getMethod("getStorageController")
                .invoke(runtime)
            storageController.javaClass
                .getMethod("clearDataForSessionContext", String::class.java)
                .invoke(storageController, profile.id)
            appState.removeProfile(profile.id)
            appState.addLog("Données du profil ${profile.name} : demande d'effacement envoyée à GeckoView")
        } catch (error: Exception) {
            Log.e("SD-Privacy", "Impossible d'effacer le contexte du profil ${profile.id}", error)
            appState.addLog("⚠️ Suppression annulée : impossible d'effacer les données de ${profile.name}")
        }
    }

    private fun trySetBool(target: Any, names: List<String>, value: Boolean) {
        for (n in names) {
            try {
                val m = target.javaClass.getMethod(n, Boolean::class.javaPrimitiveType)
                m.invoke(target, value)
                return
            } catch (_: Throwable) {}
        }
    }

    private fun closeCurrent() {
        currentController?.stop()
        currentController = null
        val s = currentSession
        currentSession = null
        try { s?.close() } catch (e: Exception) { Log.e("SD-Batch", "close", e) }
    }

    private fun applyStatsJson(profileId: String, json: JSONObject) {
        appState.updateStats(profileId) { st ->
            var s = st
            if (json.has("balance") && !json.isNull("balance")) s = s.copy(balance = json.optDouble("balance", s.balance))
            if (json.has("validated") && !json.isNull("validated")) s = s.copy(validated = json.optInt("validated", s.validated))
            if (json.has("verifying") && !json.isNull("verifying")) s = s.copy(verifying = json.optInt("verifying", s.verifying))
            if (json.has("rejected") && !json.isNull("rejected")) s = s.copy(rejected = json.optInt("rejected", s.rejected))
            if (json.has("in_progress") && !json.isNull("in_progress")) s = s.copy(inProgress = json.optInt("in_progress", s.inProgress))
            if (json.has("gain") && !json.isNull("gain")) s = s.copy(todayGain = json.optDouble("gain", s.todayGain))
            if (json.has("count") && !json.isNull("count")) s = s.copy(todayCount = json.optInt("count", s.todayCount))
            s.copy(lastUpdate = System.currentTimeMillis())
        }
    }
}
