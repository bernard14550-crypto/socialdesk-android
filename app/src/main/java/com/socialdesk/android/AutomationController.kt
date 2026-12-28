package com.socialdesk.android

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import kotlin.random.Random

enum class AutomationSpeed(val label: String, val pollingDelayMs: Long) {
    SLOW("Lent", 2_500L),
    NORMAL("Normal", 2_000L),
    FAST("Rapide", 1_500L)
}

data class AutomationConfig(
    var allowFollow: Boolean = true,
    var allowLike: Boolean = false,
    var warmupEvery: Int = 8,
    var maxTaskLoop: Int = 40,
    var maxVerifyLoop: Int = 30,
    var maxTasksPerRun: Int = 5,
    var taskDelayMs: Long = 2000L
)

class AutomationController(
    private val context: Context,
    private val session: GeckoSession,
    private val config: AutomationConfig = AutomationConfig(),
    private val onStatus: (String) -> Unit = {},
    private val onStatsUpdate: (JSONObject) -> Unit = {},
    private val onTaskConfirmed: (String) -> Unit = {},
    private val onRunLimitReached: () -> Unit = {},
    private val onLoginRequired: () -> Unit = {},
    private val onUrlChanged: (String) -> Unit = {}
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var currentJob: Job? = null
    private var pauseUntil: Long = 0L
    private var verifyMode: String = "click"
    private var lastPrUrl: String? = null
    private var running: Boolean = false
    private var paused: Boolean = false
    private var pendingResult: CompletableDeferred<String>? = null
    private var tasksDoneThisRun: Int = 0
    private var lastTaskKind: String = "follow"
    @Volatile private var pollingDelayMs: Long = config.taskDelayMs.coerceIn(1_500L, 5_000L)

    fun updateSpeed(speed: AutomationSpeed) {
        pollingDelayMs = speed.pollingDelayMs
    }

    fun start(initialUrl: String? = null) {
        if (running) return
        running = true
        paused = false
        Log.d(TAG, "started")
        onStatus("▶ Automatisation active")

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            private var pendingUrl: String? = null
            override fun onPageStart(s: GeckoSession, url: String) {
                if (url.startsWith("javascript:")) {
                    pendingUrl = null
                    return
                }
                pendingUrl = url
            }
            override fun onPageStop(s: GeckoSession, success: Boolean) {
                if (!success) return
                val url = pendingUrl ?: return
                if (url.startsWith("javascript:")) return
                handleLocation(url)
            }
            override fun onProgressChange(s: GeckoSession, progress: Int) {}
            override fun onSecurityChange(s: GeckoSession, info: GeckoSession.ProgressDelegate.SecurityInformation) {}
        }

        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val msg = prompt.message ?: ""
                if (msg.startsWith(ALERT_PREFIX)) {
                    val value = msg.substring(ALERT_PREFIX.length)
                    val deferred = pendingResult
                    if (deferred != null && !deferred.isCompleted) {
                        deferred.complete(value)
                    }
                } else {
                    Log.d(TAG, "site alert: ${msg.take(100)}")
                }
                return GeckoResult.fromValue(prompt.dismiss())
            }
        }

        if (initialUrl != null) {
            handleLocation(initialUrl)
        }
    }

    fun togglePause(): Boolean {
        paused = !paused
        onStatus(if (paused) "⏸ Automatisation en pause" else "▶ Automatisation reprise")
        return paused
    }

    fun isPausedNow(): Boolean = paused

    fun stop() {
        running = false
        paused = false
        currentJob?.cancel()
        currentJob = null
        scope.cancel()
        Log.d(TAG, "stopped")
        onStatus("⏹ Automatisation arrêtée")
    }

    private suspend fun waitIfPaused() {
        while (running && paused) {
            delay(400)
        }
    }

    private fun handleLocation(url: String) {
        if (!running) return
        if (url.startsWith("javascript:")) return
        val host = Uri.parse(url).host.orEmpty()
        if (isPrSocial(host)) lastPrUrl = url
        onUrlChanged(url)
        Log.d(TAG, "URL: $url (host=$host)")
        currentJob?.cancel()
        currentJob = scope.launch {
            delay(1200)
            try { route(url, host) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.e(TAG, "route", e) }
        }
    }

    private suspend fun route(url: String, host: String) {
        when {
            isPrSocial(host) -> handlePrSocial(url)
            isInstagram(host) -> handleInstagram(url)
        }
    }

    private fun isPrSocial(host: String) = host == "pr.social" || host.endsWith(".pr.social")
    private fun isInstagram(host: String) = host == "instagram.com" || host.endsWith(".instagram.com")

    private suspend fun handlePrSocial(url: String) {
        runStealth()
        when {
            url.contains("/tasks") -> handleTasks()
            url.contains("/my-tasks") -> handleStatsPage()
            url.contains("/dashboard") -> handleStatsPage()
            else -> handleVerifyOrPanel()
        }
    }

    private suspend fun refreshStats() {
        val r = evalScript("12_auto_stats.js")
        if (r != null) {
            onStatsUpdate(r)
        }
    }

    private suspend fun handleStatsPage() {
        refreshStats()
        onStatus("📊 Statistiques mises à jour")
    }

    private suspend fun handleTasks() {
        onStatus("🔎 Scan des tâches...")
        injectPrFlags()
        refreshStats()
        var iter = 0
        while (running && iter++ < config.maxTaskLoop) {
            waitIfPaused()
            if (!running) return

            if (config.maxTasksPerRun > 0 && tasksDoneThisRun >= config.maxTasksPerRun) {
                onStatus("✅ Objectif atteint ($tasksDoneThisRun/${config.maxTasksPerRun})")
                onRunLimitReached()
                return
            }

            if (System.currentTimeMillis() < pauseUntil) {
                val wait = (pauseUntil - System.currentTimeMillis()) / 1000
                onStatus("⏳ Pause ${wait}s")
                delay(minOf(wait * 1000 + 500, 10_000L))
                continue
            }

            val r = evalScript("13_auto_select.js")
            if (r == null) { delay(pollingDelayMs); continue }
            when (r.optString("r")) {
                "clicked", "continue" -> {
                    lastTaskKind = r.optString("k", lastTaskKind)
                    onStatus("🖱 Carte cliquée")
                    return
                }
                "pending_verify" -> {
                    lastTaskKind = r.optString("k", lastTaskKind)
                    verifyMode = "click"
                    handleVerify()
                    if (running) continue
                    return
                }
                "open_panel" -> { return }
                "none" -> delay(pollingDelayMs)
                "next", "scrolled" -> delay(1500)
                "pr_pause" -> {
                    val secs = r.optLong("pauseSeconds", 120L)
                    pauseUntil = System.currentTimeMillis() + secs * 1000L
                    onStatus("⏸ Pause PR.Social ${secs}s")
                    delay(2000)
                }
                "rate_429" -> {
                    val secs = r.optLong("retryAfter", 30L)
                    pauseUntil = System.currentTimeMillis() + secs * 1000L
                    onStatus("⚠️ Rate limit ${secs}s")
                    delay(2000)
                }
                "follow_review_lock" -> {
                    onStatus("🔒 Follows en revue - pause 5 min")
                    pauseUntil = System.currentTimeMillis() + 300_000L
                    return
                }
                "inprogress_alert" -> delay(3000)
                "closed" -> return
                "login" -> {
                    onStatus("🔑 Login PR.Social requis")
                    onLoginRequired()
                    return
                }
                "none" -> { session.reload(); delay(3000) }
                "error" -> { Log.e(TAG, "select: ${r.optString("msg")}"); delay(5000) }
                else -> delay(2000)
            }
        }
    }

    private suspend fun handleVerifyOrPanel() {
        waitIfPaused()
        val start = evalScript("08_auto_start.js")
        when (start?.optString("r")) {
            "started" -> {
                onStatus("🚀 Tâche démarrée")
                delay(1500)
                handleLinkAndNavigate()
                return
            }
            "skipped", "next_task", "waiting", "none" -> {
                handleVerify()
                if (running) {
                    if (config.maxTasksPerRun > 0 && tasksDoneThisRun >= config.maxTasksPerRun) {
                        onRunLimitReached()
                    } else {
                        session.loadUri(lastPrUrl ?: "https://pr.social/tasks")
                    }
                }
                return
            }
            "rate_429" -> {
                pauseUntil = System.currentTimeMillis() + (start.optLong("retryAfter", 30) * 1000L)
                return
            }
            "follow_review_lock" -> {
                pauseUntil = System.currentTimeMillis() + 300_000L
                return
            }
            "conflict_409" -> { delay(3000); return }
            else -> {
                handleVerify()
                if (running && config.maxTasksPerRun > 0 && tasksDoneThisRun >= config.maxTasksPerRun) {
                    onRunLimitReached()
                }
            }
        }
    }

    private suspend fun handleLinkAndNavigate() {
        var iter = 0
        while (running && iter++ < 20) {
            waitIfPaused()
            val r = evalScript("10_auto_link.js")
            if (r == null) { delay(1500); continue }
            when (r.optString("r")) {
                "link" -> {
                    val u = r.optString("u")
                    if (u.isNotEmpty()) {
                        onStatus("🌐 Navigation vers $u")
                        session.loadUri(u)
                    }
                    return
                }
                "waiting", "none" -> delay(1500)
                "skipped" -> return
                else -> delay(1500)
            }
        }
    }

    private suspend fun handleInstagram(url: String) {
        runStealth()
        val who = evalScript("02_ig_whoami.js")
        if (who?.optBoolean("login", false) == true) {
            onStatus("🔑 Login Instagram requis")
            onLoginRequired()
            return
        }
        val isPost = Regex("instagram\\.com/(p|reel|reels|tv)/").containsMatchIn(url)
        if (isPost) handleIgPost() else handleIgProfile()
    }

    private suspend fun handleIgProfile() {
        injectIgFlags()
        val st = evalScript("04_auto_ig_state.js")
        if (st == null) { delay(1500); backToPr(); return }
        onStatus("📸 IG profil : ${st.optString("r")}")
        when (st.optString("r")) {
            "follow" -> {
                val c = evalScript("05_auto_ig_follow.js")
                if (c != null && (c.optString("r") == "clicked" || c.optString("r") == "already")) {
                    delay(2500L + Random.nextLong(0, 1500))
                }
                verifyMode = "click"
                backToPr()
            }
            "following", "unavailable", "unknown" -> {
                delay(1500); verifyMode = "click"; backToPr()
            }
            "login" -> onLoginRequired()
            else -> { delay(1200); verifyMode = "click"; backToPr() }
        }
    }

    private suspend fun handleIgPost() {
        injectIgFlags()
        val st = evalScript("03_ig_like_state.js")
        if (st == null) { delay(1500); backToPr(); return }
        onStatus("❤️ IG post : ${st.optString("r")}")
        when (st.optString("r")) {
            "liked", "unavailable", "unknown" -> { delay(1500); verifyMode = "click"; backToPr() }
            "not" -> {
                val c = evalScript("07_ig_like.js")
                if (c != null && (c.optString("r") == "clicked" || c.optString("r") == "located")) {
                    delay(1500L + Random.nextLong(0, 1200))
                }
                verifyMode = "click"
                backToPr()
            }
            "login" -> onLoginRequired()
            else -> { delay(1200); verifyMode = "click"; backToPr() }
        }
    }

    private fun backToPr() {
        val target = lastPrUrl
        if (target != null) {
            onStatus("↩ Retour PR.Social")
            session.loadUri(target)
        } else {
            session.goBack()
        }
    }

    private suspend fun handleVerify() {
        onStatus("🔍 Vérification ($verifyMode)")
        injectPrFlags()
        evalRaw("window.__pbVerifyMode='$verifyMode';")
        var iter = 0
        while (running && iter++ < config.maxVerifyLoop) {
            waitIfPaused()
            if (!running) return
            val r = evalScript("11_auto_verify.js")
            if (r == null) { delay(pollingDelayMs); continue }
            when (r.optString("r")) {
                "clicked_verify" -> {
                    lastTaskKind = r.optString("k", lastTaskKind)
                    verifyMode = "check_only"
                    evalRaw("window.__pbVerifyMode='check_only';")
                    delay(1500)
                }
                "confirmed" -> {
                    tasksDoneThisRun++
                    onTaskConfirmed(lastTaskKind)
                    refreshStats()
                    onStatus("✅ Tâche confirmée ($tasksDoneThisRun/${config.maxTasksPerRun})")
                    verifyMode = "click"
                    if (config.maxTasksPerRun > 0 && tasksDoneThisRun >= config.maxTasksPerRun) {
                        onRunLimitReached()
                    }
                    return
                }
                "still_pending" -> {
                    val obs = r.optString("obstacle")
                    if (obs == "expired" || obs == "not_done") {
                        evalRaw("window.__pbVerifyMode='next_task';")
                        delay(800); verifyMode = "click"; return
                    }
                    delay((r.optLong("waitSeconds", 0L) * 1000L).coerceAtLeast(2000L))
                }
                "wait_countdown" -> delay(r.optLong("waitSeconds", 2L) * 1000L)
                "obstacle" -> {
                    if (r.optString("obstacle") == "expired") {
                        evalRaw("window.__pbVerifyMode='next_task';")
                        delay(800); verifyMode = "click"; return
                    }
                    delay(3000)
                }
                "kept_task" -> { verifyMode = "click"; return }
                "none" -> { delay(pollingDelayMs); verifyMode = "click"; evalRaw("window.__pbVerifyMode='click';") }
                else -> delay(2000)
            }
        }
        verifyMode = "click"
    }

    private fun injectPrFlags() {
        val js = "window.__pbAllowFollow=${config.allowFollow};" +
                "window.__pbAllowLike=${config.allowLike};" +
                "window.__pbForceCancel=false;" +
                "window.__pbVerifyMode='$verifyMode';" +
                "window.__pbSkipContinue=false;" +
                "window.__pbWaitInProgress=false;"
        evalRaw(js)
    }

    private fun injectIgFlags() {
        evalRaw("window.__pbWarmupAllowLike=true;window.__pbLocateOnly=false;")
    }

    private suspend fun runStealth() {
        val js = loadScript("01_stealth.js") ?: return
        evalRaw(js)
    }

    private fun evalRaw(js: String) {
        try {
            val encoded = Uri.encode(js)
            session.loadUri("javascript:$encoded")
        } catch (e: Exception) {
            Log.e(TAG, "evalRaw", e)
        }
    }

    private suspend fun evalScript(name: String): JSONObject? {
        val js = loadScript(name) ?: return null
        val quoted = JSONObject.quote(js)
        val wrapped = "(function(){try{var __r=eval($quoted);" +
            "if(typeof __r!=='string'){__r=JSON.stringify(__r);}" +
            "alert('$ALERT_PREFIX'+String(__r));}" +
            "catch(e){alert('$ALERT_PREFIX'+JSON.stringify({r:'error',msg:String(e)}));}})()"

        val deferred = CompletableDeferred<String>()
        pendingResult = deferred
        evalRaw(wrapped)

        val result = withTimeoutOrNull(8000L) { deferred.await() }
        pendingResult = null
        Log.d(TAG, "evalScript $name -> ${result?.take(150)}")
        return if (result != null) parseResult(result) else null
    }

    private fun parseResult(s: String): JSONObject? = try {
        JSONObject(s)
    } catch (_: Exception) {
        null
    }

    private fun loadScript(name: String): String? = try {
        context.assets.open("scripts/$name").bufferedReader().use { it.readText() }
    } catch (e: Exception) {
        Log.e(TAG, "load $name: ${e.message}")
        null
    }

    companion object {
        private const val TAG = "SD-Auto"
        private const val ALERT_PREFIX = "__PB_RESULT__:"
    }
}
