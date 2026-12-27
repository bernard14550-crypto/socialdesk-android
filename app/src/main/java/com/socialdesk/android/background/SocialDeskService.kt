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

    override fun onCreate() {
        super.onCreate()
        sessionManager = GeckoSessionManager.get(this)
        profileRepository = ProfileRepository(this)
        taskCoordinator = ProfileTaskCoordinator(this)
        taskQueue = TaskQueueRepository(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            sessionManager.closeAll()
            profileRepository.ensureTenProfiles().forEach {
                taskCoordinator.setState(it.id, ProfileWorkState.PAUSED)
            }
            isRunning = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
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
        profiles.forEach { taskCoordinator.setState(it.id, ProfileWorkState.OPENING) }
        sessionManager.openAll(profiles)
        profiles.forEach { taskCoordinator.setState(it.id, ProfileWorkState.SESSION_OPEN) }
        val assignedTasks = taskQueue.assignQueued(profiles.map { it.id })
        taskCoordinator.log("Dix sessions GeckoView ouvertes; une seule vue est affichée à la fois.")
        taskCoordinator.log("${assignedTasks.size} tâche(s) en attente attribuées aux profils pour validation utilisateur.")
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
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
        private const val CHANNEL_ID = "socialdesk_background"
        private const val NOTIFICATION_ID = 7401

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, SocialDeskService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, SocialDeskService::class.java).setAction(ACTION_STOP)
            )
        }
    }
}
