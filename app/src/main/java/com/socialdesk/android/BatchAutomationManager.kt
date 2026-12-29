package com.socialdesk.android

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
    private var manualSession: GeckoSession? = null
    private var manualController: AutomationController? = null
    private var lastUrl: String = "https://pr.social/tasks"

    private data class RunningHandle(
        val profile: SocialProfile,
        val session: GeckoSession,
        val controller: AutomationController,
        val done: CompletableDeferred<Unit>
    )

    private val activeHandles = mutableMapOf<String, RunningHandle>()
    private var displayProfileId: String? = null

    fun openProfileForManualBrowse(profile: SocialProfile) {
        scope.launch {
            if (!appState.isRunning.value) {
                appState.isPaused.value = false
                appState.batchMode.value = false
            }
            val session = createSession(profile)
            manualSession = session
            if (!appState.activeProfileIds.contains(profile.id)) {
                appState.activeProfileIds.add(profile.id)
            }
            appState.currentProfileId.value = profile.id
            appState.statusText.value = "Connecte-toi puis appuie sur ▶"
            onActiveSession(session, profile)
            delay(800)
            lastUrl = "https://pr.social/tasks"
            session.loadUri(lastUrl)
        }
    }

    fun startSingleProfileAutomation(profile: SocialProfile) {
        scope.launch {
            appState.isRunning.value = true
            appState.isPaused.value = false
            if (!appState.batchMode.value) {
                appState.batchTotal.value = appState.activeProfileIds.size + 1
                appState.batchIndex.value = 0
            }
            val handle = launchHandle(profile, autoStart = true)
            displayProfileId = profile.id
            onActiveSession(handle.session, profile)

            handle.done.await()

            handle.controller.stop()
            try { handle.session.close() } catch (_: Exception) {}
            activeHandles.remove(profile.id)
            appState.activeProfileIds.remove(profile.id)

            if (activeHandles.isEmpty()) {
                appState.isRunning.value = false
                appState.isPaused.value = false
                appState.currentProfileId.value = null
                onActiveSession(null, null)
            }
        }
    }

    fun startOrResumeCurrent() {
        if (appState.isRunning.value && appState.isPaused.value) {
            togglePause()
            return
        }
        if (appState.isRunning.value && !appState.isPaused.value) return

        val profile = appState.profiles.firstOrNull { it.id == appState.currentProfileId.value }
            ?: appState.profiles.firstOrNull { it.enabled }
            ?: return

        if (manualSession != null && manualController == null) {
            val session = manualSession ?: return
            appState.isRunning.value = true
            appState.isPaused.value = false
            appState.currentProfileId.value = profile.id

            val controller = buildManualController(session, profile)
            manualController = controller
            controller.start(initialUrl = lastUrl)
            return
        }

        startSingleProfileAutomation(profile)
    }

    private fun buildManualController(session: GeckoSession, profile: SocialProfile): AutomationController {
        return AutomationController(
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
            onRunLimitReached = {
                manualController?.stop()
                manualController = null
                appState.isRunning.value = false
                appState.isPaused.value = false
            },
            onLoginRequired = {
                appState.updateStats(profile.id) { it.copy(lastStatus = "Login requis") }
                appState.addLog("[${profile.name}] 🔑 Login requis")
                manualController?.stop()
                manualController = null
                appState.isRunning.value = false
                appState.isPaused.value = false
            },
            onUrlChanged = { url -> lastUrl = url }
        )
    }

    private fun launchHandle(profile: SocialProfile, autoStart: Boolean): RunningHandle {
        appState.updateStats(profile.id) { it.copy(tasksDoneThisRun = 0) }
        val session = createSession(profile)
        val deferred = CompletableDeferred<Unit>()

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
            onRunLimitReached = {
                if (!deferred.isCompleted) deferred.complete(Unit)
            },
            onLoginRequired = {
                appState.updateStats(profile.id) { it.copy(lastStatus = "Login requis") }
                appState.addLog("[${profile.name}] 🔑 Login requis")
                if (!deferred.isCompleted) deferred.complete(Unit)
            },
            onUrlChanged = { url -> lastUrl = url }
        )

        val handle = RunningHandle(profile, session, controller, deferred)
        activeHandles[profile.id] = handle
        if (!appState.activeProfileIds.contains(profile.id)) {
            appState.activeProfileIds.add(profile.id)
        }
        if (appState.currentProfileId.value == null) {
            appState.currentProfileId.value = profile.id
        }

        if (autoStart) {
            controller.start(initialUrl = lastUrl)
            session.loadUri(lastUrl)
        } else {
            session.loadUri(lastUrl)
        }
        return handle
    }

    fun runBatchPool() {
        val enabled = appState.profiles.filter { it.enabled }
        if (enabled.isEmpty()) {
            appState.addLog("⚠️ Aucun profil activé")
            return
        }
        val staggerMs = appState.staggerDelayMs.value.coerceAtLeast(0L)

        batchJob?.cancel()
        batchJob = scope.launch {
            appState.isRunning.value = true
            appState.isPaused.value = false
            appState.batchMode.value = true
            appState.batchTotal.value = enabled.size
            appState.batchIndex.value = 0
            closeAllActive()

            val timeoutMs = maxOf(180_000L, appState.tasksPerProfile.value * 90_000L)
            val handles = mutableListOf<RunningHandle>()

            for ((idx, profile) in enabled.withIndex()) {
                if (!appState.isRunning.value) break
                appState.statusText.value = "🚀 Démarrage ${idx + 1}/${enabled.size} : ${profile.name}"
                val h = launchHandle(profile, autoStart = true)
                handles.add(h)
                if (idx == 0) {
                    displayProfileId = profile.id
                    onActiveSession(h.session, profile)
                }
                if (idx < enabled.lastIndex && staggerMs > 0) {
                    delay(staggerMs)
                }
            }

            var doneCount = 0
            coroutineScope {
                handles.map { h ->
                    async {
                        withTimeoutOrNull(timeoutMs) { h.done.await() }
                        h.controller.stop()
                        try { h.session.close() } catch (_: Exception) {}
                        activeHandles.remove(h.profile.id)
                        appState.activeProfileIds.remove(h.profile.id)
                        doneCount++
                        appState.batchIndex.value = doneCount

                        if (displayProfileId == h.profile.id) {
                            val next = activeHandles.values.firstOrNull()
                            if (next != null) {
                                displayProfileId = next.profile.id
                                onActiveSession(next.session, next.profile)
                            } else {
                                displayProfileId = null
                                onActiveSession(null, null)
                            }
                        }
                    }
                }.awaitAll()
            }

            appState.batchMode.value = false
            appState.isRunning.value = false
            appState.isPaused.value = false
            appState.currentProfileId.value = null
            appState.activeProfileIds.clear()
            appState.statusText.value = "✅ Terminé"
            appState.addLog("✅ Terminé (${handles.size} profils)")
            onActiveSession(null, null)
        }
    }

    fun togglePause() {
        val newPaused = !appState.isPaused.value
        appState.isPaused.value = newPaused
        activeHandles.values.forEach { it.controller.setPaused(newPaused) }
        manualController?.setPaused(newPaused)
        appState.statusText.value = if (newPaused) "⏸ Pause globale" else "▶ Reprise"
    }

    fun stopAll() {
        appState.isRunning.value = false
        appState.isPaused.value = false
        appState.batchMode.value = false
        appState.batchIndex.value = 0
        appState.batchTotal.value = 0
        batchJob?.cancel()
        batchJob = null
        closeAllActive()
        appState.currentProfileId.value = null
        appState.statusText.value = "⏹ Arrêté"
        appState.addLog("⏹ Automatisation arrêtée")
        onActiveSession(null, null)
    }

    private fun closeAllActive() {
        activeHandles.values.forEach { h ->
            h.controller.stop()
            try { h.session.close() } catch (_: Exception) {}
        }
        activeHandles.clear()
        manualController?.stop()
        manualController = null
        try { manualSession?.close() } catch (_: Exception) {}
        manualSession = null
        appState.activeProfileIds.clear()
    }

    private suspend fun runOneProfileSequential(profile: SocialProfile, isBatch: Boolean) {
        closeAllActive()
        appState.updateStats(profile.id) { it.copy(tasksDoneThisRun = 0) }

        val handle = launchHandle(profile, autoStart = true)
        displayProfileId = profile.id
        appState.currentProfileId.value = profile.id
        onActiveSession(handle.session, profile)

        val timeoutMs = if (isBatch) maxOf(180_000L, appState.tasksPerProfile.value * 90_000L) else Long.MAX_VALUE
        try {
            if (isBatch) {
                withTimeoutOrNull(timeoutMs) { handle.done.await() }
            } else {
                handle.done.await()
            }
        } finally {
            handle.controller.stop()
            try { handle.session.close() } catch (_: Exception) {}
            activeHandles.remove(profile.id)
            appState.activeProfileIds.remove(profile.id)
            if (displayProfileId == profile.id) {
                displayProfileId = null
                onActiveSession(null, null)
            }
        }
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
        stopAll()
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
