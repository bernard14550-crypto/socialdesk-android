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
import com.socialdesk.android.R
import com.socialdesk.android.browser.GeckoSessionManager
import com.socialdesk.android.data.ProfileRepository
import com.socialdesk.android.tasks.ProfileTaskCoordinator
import com.socialdesk.android.tasks.ProfileWorkState
import com.socialdesk.android.tasks.TaskQueueRepository

class SocialDeskService : Service() {
    private lateinit var sessionManager: GeckoSessionManager
    private lateinit var profileRepository: ProfileRepository
    private lateinit var taskCoordinator: ProfileTaskCoordinator
    private lateinit var taskQueue: TaskQueueRepository
    private var floatingBubble: FloatingProgressBubble? = null
    private var activeProfileId: String = "b1"
    private val refreshHandler = Handler(Looper.getMainLooper())
    private val refreshBubble = object : Runnable {
        override fun run() {
            val paused = taskCoordinator.getState(activeProfileId) == ProfileWorkState.PAUSED
            floatingBubble?.refresh(activeProfileId, paused)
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
            floatingBubble?.hide()
            floatingBubble = null
            profileRepository.ensureTenProfiles().forEach {
                taskCoordinator.setState(it.id, ProfileWorkState.PAUSED)
            }
            isRunning = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }

        if (action == ACTION_OPEN_TASK) {
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isRunning = true
            val profileId = intent?.getStringExtra(EXTRA_PROFILE_ID) ?: return START_NOT_STICKY
            val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return START_NOT_STICKY
            openTaskForProfile(profileId, taskId)
            return START_STICKY
        }

        if (action == ACTION_NEXT_TASK) {
            val profileId = intent?.getStringExtra(EXTRA_PROFILE_ID) ?: return START_NOT_STICKY
            openNextTaskForProfile(profileId)
            return START_STICKY
        }

        if (action == ACTION_PAUSE_PROFILE || action == ACTION_RESUME_PROFILE) {
            activeProfileId = intent?.getStringExtra(EXTRA_PROFILE_ID) ?: activeProfileId
            val paused = action == ACTION_PAUSE_PROFILE
            taskCoordinator.setState(activeProfileId,
                if (paused) ProfileWorkState.PAUSED else ProfileWorkState.SESSION_OPEN)
            floatingBubble?.refresh(activeProfileId, paused)
            if (!paused) openNextTaskForProfile(activeProfileId)
            return START_STICKY
        }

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

        isRunning = true
        val profiles = profileRepository.ensureTenProfiles()
        activeProfileId = intent?.getStringExtra(EXTRA_PROFILE_ID) ?: profiles.first().id
        val profile = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.first()
        activeProfileId = profile.id
        taskCoordinator.setState(profile.id, ProfileWorkState.OPENING)
        sessionManager.load(profile, profile.lastUrl)
        taskCoordinator.setState(profile.id, ProfileWorkState.SESSION_OPEN)
        showFloatingBubble(profile.id)
        taskCoordinator.log("${profile.name} lancé manuellement. Une seule session est chargée par lancement.")
        return START_STICKY
    }

    private fun openTaskForProfile(profileId: String, taskId: String) {
        if (taskCoordinator.getState(profileId) == ProfileWorkState.PAUSED) {
            taskCoordinator.log(profileId + " : tâche en attente, profil en pause.")
            return
        }
        val task = taskQueue.getAll().firstOrNull {
            it.id == taskId && it.assignedProfileId == profileId
        } ?: return
        activeProfileId = profileId
        taskQueue.updateStatus(task.id, com.socialdesk.android.tasks.TaskStatus.IN_PROGRESS,
            "Page ouverte par le moteur de navigation ; action finale à confirmer manuellement.")
        val profile = profileRepository.getProfiles().firstOrNull { it.id == profileId } ?: return
        task.targetUrl?.let { url -> sessionManager.load(profile, url) }
        showFloatingBubble(profileId)
        taskCoordinator.setState(profileId, ProfileWorkState.SESSION_OPEN)
        floatingBubble?.refresh(profileId, false)
        taskCoordinator.log(profileId + " : tâche ouverte — " + task.title)
    }

    private fun openNextTaskForProfile(profileId: String) {
        if (taskCoordinator.getState(profileId) == ProfileWorkState.PAUSED) return
        val next = taskQueue.getAll().firstOrNull {
            it.assignedProfileId == profileId &&
                (it.status == com.socialdesk.android.tasks.TaskStatus.REVIEW_REQUIRED ||
                 it.status == com.socialdesk.android.tasks.TaskStatus.ASSIGNED)
        }
        if (next == null) {
            taskCoordinator.log(profileId + " : aucune autre tâche en attente.")
            return
        }
        openTaskForProfile(profileId, next.id)
    }

    private fun showFloatingBubble(profileId: String) {
        if (!android.provider.Settings.canDrawOverlays(this)) return
        activeProfileId = profileId
        floatingBubble?.hide()
        floatingBubble = FloatingProgressBubble(
            this,
            onToggle = {
                val paused = taskCoordinator.getState(activeProfileId) == ProfileWorkState.PAUSED
                val next = if (paused) ACTION_RESUME_PROFILE else ACTION_PAUSE_PROFILE
                startService(Intent(this, SocialDeskService::class.java)
                    .setAction(next).putExtra(EXTRA_PROFILE_ID, activeProfileId))
            },
            onOpen = {
                val open = Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(EXTRA_PROFILE_ID, activeProfileId)
                startActivity(open)
            }
        ).also { it.show(profileId, taskCoordinator.getState(profileId) == ProfileWorkState.PAUSED) }
        refreshHandler.removeCallbacks(refreshBubble)
        refreshHandler.post(refreshBubble)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        refreshHandler.removeCallbacks(refreshBubble)
        floatingBubble?.hide()
        floatingBubble = null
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
            .setContentTitle("SocialDesk · sessions en arrière-plan")
            .setContentText("Gestion des 10 profils active. Les pages cachées restent soumises aux limites Android.")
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
                description = "État du gestionnaire multi-profils SocialDesk"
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
        const val EXTRA_PROFILE_ID = "profile_id"
        const val EXTRA_TASK_ID = "task_id"
        private const val CHANNEL_ID = "socialdesk_background"
        private const val NOTIFICATION_ID = 7401

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context, profileId: String) {
            val intent = Intent(context, SocialDeskService::class.java)
                .setAction(ACTION_START_PROFILE).putExtra(EXTRA_PROFILE_ID, profileId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun openTask(context: Context, profileId: String, taskId: String) {
            val intent = Intent(context, SocialDeskService::class.java)
                .setAction(ACTION_OPEN_TASK)
                .putExtra(EXTRA_PROFILE_ID, profileId)
                .putExtra(EXTRA_TASK_ID, taskId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun advanceToNextTask(context: Context, profileId: String) {
            val intent = Intent(context, SocialDeskService::class.java)
                .setAction(ACTION_NEXT_TASK)
                .putExtra(EXTRA_PROFILE_ID, profileId)
            context.startService(intent)
        }

        fun pauseProfile(context: Context, profileId: String) {
            context.startService(Intent(context, SocialDeskService::class.java)
                .setAction(ACTION_PAUSE_PROFILE).putExtra(EXTRA_PROFILE_ID, profileId))
        }

        fun resumeProfile(context: Context, profileId: String) {
            context.startService(Intent(context, SocialDeskService::class.java)
                .setAction(ACTION_RESUME_PROFILE).putExtra(EXTRA_PROFILE_ID, profileId))
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, SocialDeskService::class.java).setAction(ACTION_STOP)
            )
        }
    }
}
