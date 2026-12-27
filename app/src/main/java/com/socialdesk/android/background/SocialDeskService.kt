package com.socialdesk.android.background

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.socialdesk.android.MainActivity
import com.socialdesk.android.browser.GeckoSessionManager
import com.socialdesk.android.data.ProfileRepository
import com.socialdesk.android.tasks.ProfileTaskCoordinator
import com.socialdesk.android.tasks.ProfileWorkState
import com.socialdesk.android.tasks.TaskQueueRepository
import com.socialdesk.android.tasks.TaskStatus

class SocialDeskService : Service() {
    private lateinit var sessionManager: GeckoSessionManager
    private lateinit var profileRepository: ProfileRepository
    private lateinit var taskCoordinator: ProfileTaskCoordinator
    private lateinit var taskQueue: TaskQueueRepository
    private val floatingBubbles = linkedMapOf<String, FloatingProgressBubble>()
    private val refreshHandler = Handler(Looper.getMainLooper())

    private val refreshBubbles = object : Runnable {
        override fun run() {
            floatingBubbles.forEach { (profileId, bubble) ->
                bubble.refresh(taskCoordinator.getState(profileId) == ProfileWorkState.PAUSED)
            }
            if (isRunning) refreshHandler.postDelayed(this, 1500L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        sessionManager = GeckoSessionManager.get(this)
        profileRepository = ProfileRepository(this)
        taskCoordinator = ProfileTaskCoordinator(this)
        taskQueue = TaskQueueRepository(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        if (action == ACTION_STOP) {
            hideAllBubbles()
            startedProfiles().forEach { taskCoordinator.setState(it, ProfileWorkState.PAUSED) }
            persistStartedProfiles(emptySet())
            isRunning = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        if (intent == null) {
            restoreStartedProfiles()
            return if (floatingBubbles.isEmpty()) START_NOT_STICKY else START_STICKY
        }

        when (action) {
            ACTION_SET_BUBBLES -> {
                enterForeground()
                isRunning = true
                val visible = intent.getBooleanExtra(EXTRA_BUBBLES_VISIBLE, true)
                getSharedPreferences(PREFS_RUNTIME, MODE_PRIVATE).edit().putBoolean(KEY_BUBBLES_VISIBLE, visible).apply()
                if (visible) startedProfiles().forEach { showFloatingBubble(it) }
                else {
                    floatingBubbles.values.forEach { it.hide() }
                    floatingBubbles.clear()
                    refreshHandler.removeCallbacks(refreshBubbles)
                }
            }
            ACTION_OPEN_TASK -> {
                enterForeground()
                isRunning = true
                val profileId = intent.getStringExtra(EXTRA_PROFILE_ID) ?: return START_NOT_STICKY
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return START_NOT_STICKY
                rememberStartedProfile(profileId)
                openTaskForProfile(profileId, taskId)
            }

            ACTION_NEXT_TASK -> {
                enterForeground()
                isRunning = true
                val profileId = intent.getStringExtra(EXTRA_PROFILE_ID) ?: return START_NOT_STICKY
                rememberStartedProfile(profileId)
                openNextTaskForProfile(profileId)
            }

            ACTION_PAUSE_PROFILE, ACTION_RESUME_PROFILE -> {
                enterForeground()
                isRunning = true
                val profileId = intent.getStringExtra(EXTRA_PROFILE_ID) ?: return START_NOT_STICKY
                rememberStartedProfile(profileId)
                val paused = action == ACTION_PAUSE_PROFILE
                taskCoordinator.setState(
                    profileId,
                    if (paused) ProfileWorkState.PAUSED else ProfileWorkState.SESSION_OPEN
                )
                showFloatingBubble(profileId)
                floatingBubbles[profileId]?.refresh(paused)
                if (!paused) {
                    taskCoordinator.log("$profileId : reprise manuelle.")
                    openNextTaskForProfile(profileId)
                }
            }

            ACTION_START_PROFILE, ACTION_START -> {
                enterForeground()
                isRunning = true
                val profiles = profileRepository.ensureTenProfiles()
                val profileId = intent.getStringExtra(EXTRA_PROFILE_ID) ?: profiles.first().id
                val profile = profiles.firstOrNull { it.id == profileId } ?: profiles.first()
                rememberStartedProfile(profile.id)
                taskCoordinator.setState(profile.id, ProfileWorkState.OPENING)
                sessionManager.load(profile, profile.lastUrl)
                taskCoordinator.setState(profile.id, ProfileWorkState.SESSION_OPEN)
                showFloatingBubble(profile.id)
                taskCoordinator.log("${profile.name} lancé. Le navigateur reste unique à l'écran ; ce profil continue en session arrière-plan.")
            }

            else -> {
                enterForeground()
                isRunning = true
                restoreStartedProfiles()
            }
        }

        return START_STICKY
    }

    private fun openTaskForProfile(profileId: String, taskId: String) {
        if (taskCoordinator.getState(profileId) == ProfileWorkState.PAUSED) {
            taskCoordinator.log("$profileId : tâche en attente, profil en pause.")
            showFloatingBubble(profileId)
            return
        }

        val task = taskQueue.getAll().firstOrNull {
            it.id == taskId && it.assignedProfileId == profileId
        } ?: return
        val profile = profileRepository.ensureTenProfiles().firstOrNull { it.id == profileId } ?: return

        taskQueue.updateStatus(
            task.id,
            TaskStatus.IN_PROGRESS,
            "Page ouverte dans $profileId. L'action Instagram doit être effectuée par l'utilisateur."
        )
        taskCoordinator.setState(profileId, ProfileWorkState.SESSION_OPEN)
        task.targetUrl?.let { sessionManager.load(profile, it) }
        showFloatingBubble(profileId)
        taskCoordinator.log("$profileId : tâche ouverte — ${task.title}")
    }

    private fun openNextTaskForProfile(profileId: String) {
        if (taskCoordinator.getState(profileId) == ProfileWorkState.PAUSED) return

        val next = taskQueue.getAll().firstOrNull {
            it.assignedProfileId == profileId &&
                (it.status == TaskStatus.REVIEW_REQUIRED || it.status == TaskStatus.ASSIGNED)
        }
        if (next == null) {
            taskCoordinator.log("$profileId : aucune tâche prête. Les tâches en vérification ne sont pas relancées.")
            showFloatingBubble(profileId)
            return
        }
        openTaskForProfile(profileId, next.id)
    }

    private fun showFloatingBubble(profileId: String) {
        val visible = getSharedPreferences(PREFS_RUNTIME, MODE_PRIVATE).getBoolean(KEY_BUBBLES_VISIBLE, true)
        if (!visible || !android.provider.Settings.canDrawOverlays(this)) return
        val bubble = floatingBubbles.getOrPut(profileId) {
            FloatingProgressBubble(
                this,
                profileId,
                onToggle = { selectedProfile ->
                    val paused = taskCoordinator.getState(selectedProfile) == ProfileWorkState.PAUSED
                    sendForegroundCommand(
                        Intent(this, SocialDeskService::class.java)
                            .setAction(if (paused) ACTION_RESUME_PROFILE else ACTION_PAUSE_PROFILE)
                            .putExtra(EXTRA_PROFILE_ID, selectedProfile)
                    )
                },
                onOpen = { selectedProfile ->
                    val open = Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra(EXTRA_PROFILE_ID, selectedProfile)
                    startActivity(open)
                }
            )
        }
        bubble.show(taskCoordinator.getState(profileId) == ProfileWorkState.PAUSED)
        refreshHandler.removeCallbacks(refreshBubbles)
        refreshHandler.post(refreshBubbles)
    }

    private fun restoreStartedProfiles() {
        val profiles = profileRepository.ensureTenProfiles()
        val selected = startedProfiles()
        if (selected.isEmpty()) return
        enterForeground()
        isRunning = true
        selected.forEach { profileId ->
            val profile = profiles.firstOrNull { it.id == profileId } ?: return@forEach
            val currentTask = taskQueue.getAll().firstOrNull {
                it.assignedProfileId == profileId &&
                    (it.status == TaskStatus.IN_PROGRESS || it.status == TaskStatus.AWAITING_VERIFICATION)
            }
            // Restore the last active task URL where possible; only one GeckoView is attached.
            sessionManager.load(profile, currentTask?.targetUrl ?: profile.lastUrl)
            showFloatingBubble(profileId)
        }
    }

    private fun startedProfiles(): Set<String> =
        getSharedPreferences(PREFS_RUNTIME, MODE_PRIVATE)
            .getStringSet(KEY_STARTED_PROFILES, emptySet())
            ?.toSet()
            ?: emptySet()

    private fun persistStartedProfiles(profiles: Set<String>) {
        getSharedPreferences(PREFS_RUNTIME, MODE_PRIVATE)
            .edit().putStringSet(KEY_STARTED_PROFILES, profiles).apply()
    }

    private fun rememberStartedProfile(profileId: String) {
        persistStartedProfiles(startedProfiles() + profileId)
    }

    private fun hideAllBubbles() {
        refreshHandler.removeCallbacks(refreshBubbles)
        floatingBubbles.values.forEach { it.hide() }
        floatingBubbles.clear()
    }

    private fun sendForegroundCommand(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
        else startService(intent)
    }

    private fun enterForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        hideAllBubbles()
        isRunning = false
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopService = PendingIntent.getService(
            this,
            2,
            Intent(this, SocialDeskService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("SocialDesk · profils en arrière-plan")
            .setContentText("Sessions de profils conservées ; un seul panneau navigateur est affiché.")
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "Arrêter", stopService)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SocialDesk en arrière-plan",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Gestion des sessions et bulles par profil SocialDesk"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val ACTION_START = "com.socialdesk.android.action.START"
        const val ACTION_STOP = "com.socialdesk.android.action.STOP"
        const val ACTION_START_PROFILE = "com.socialdesk.android.action.START_PROFILE"
        const val ACTION_PAUSE_PROFILE = "com.socialdesk.android.action.PAUSE_PROFILE"
        const val ACTION_RESUME_PROFILE = "com.socialdesk.android.action.RESUME_PROFILE"
        const val ACTION_OPEN_TASK = "com.socialdesk.android.action.OPEN_TASK"
        const val ACTION_NEXT_TASK = "com.socialdesk.android.action.NEXT_TASK"
        const val ACTION_SET_BUBBLES = "com.socialdesk.android.action.SET_BUBBLES"
        const val EXTRA_PROFILE_ID = "profile_id"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_BUBBLES_VISIBLE = "bubbles_visible"
        private const val CHANNEL_ID = "socialdesk_background"
        private const val NOTIFICATION_ID = 7401
        private const val PREFS_RUNTIME = "socialdesk_runtime"
        private const val KEY_STARTED_PROFILES = "started_profiles"
        private const val KEY_BUBBLES_VISIBLE = "bubbles_visible"

        @Volatile
        var isRunning: Boolean = false
            private set

        private fun startCommand(context: Context, intent: Intent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun start(context: Context, profileId: String) {
            startCommand(
                context,
                Intent(context, SocialDeskService::class.java)
                    .setAction(ACTION_START_PROFILE)
                    .putExtra(EXTRA_PROFILE_ID, profileId)
            )
        }

        fun openTask(context: Context, profileId: String, taskId: String) {
            startCommand(
                context,
                Intent(context, SocialDeskService::class.java)
                    .setAction(ACTION_OPEN_TASK)
                    .putExtra(EXTRA_PROFILE_ID, profileId)
                    .putExtra(EXTRA_TASK_ID, taskId)
            )
        }

        fun advanceToNextTask(context: Context, profileId: String) {
            startCommand(
                context,
                Intent(context, SocialDeskService::class.java)
                    .setAction(ACTION_NEXT_TASK)
                    .putExtra(EXTRA_PROFILE_ID, profileId)
            )
        }

        fun pauseProfile(context: Context, profileId: String) {
            startCommand(
                context,
                Intent(context, SocialDeskService::class.java)
                    .setAction(ACTION_PAUSE_PROFILE)
                    .putExtra(EXTRA_PROFILE_ID, profileId)
            )
        }

        fun resumeProfile(context: Context, profileId: String) {
            startCommand(
                context,
                Intent(context, SocialDeskService::class.java)
                    .setAction(ACTION_RESUME_PROFILE)
                    .putExtra(EXTRA_PROFILE_ID, profileId)
            )
        }

        fun setBubblesVisible(context: Context, visible: Boolean) {
            startCommand(context, Intent(context, SocialDeskService::class.java).setAction(ACTION_SET_BUBBLES).putExtra(EXTRA_BUBBLES_VISIBLE, visible))
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, SocialDeskService::class.java).setAction(ACTION_STOP)
            )
        }
    }
}
