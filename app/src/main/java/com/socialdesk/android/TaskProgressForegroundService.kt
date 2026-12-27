package com.socialdesk.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/**
 * Keeps a user-started, manual task-progress session visible in the notification shade.
 * It performs no browser interaction or social-network actions.
 */
class TaskProgressForegroundService : Service() {
    companion object {
        const val ACTION_START = "com.socialdesk.android.action.START_PROGRESS"
        const val ACTION_STOP = "com.socialdesk.android.action.STOP_PROGRESS"
        const val EXTRA_PROFILE_ID = "profile_id"
        private const val CHANNEL_ID = "manual_task_progress"
        private const val NOTIFICATION_ID = 4102
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Suivi manuel des tâches",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "État du suivi manuel de Bot by Sylvain"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val profileId = intent?.getStringExtra(EXTRA_PROFILE_ID) ?: "profil"
        val notification = buildNotification(profileId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(profileId: String): Notification {
        val stopIntent = Intent(this, TaskProgressForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            4103,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle("Bot by Sylvain · Suivi manuel")
            .setContentText("Suivi actif pour $profileId — aucune action automatique")
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    null,
                    "Arrêter",
                    stopPendingIntent
                ).build()
            )
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
