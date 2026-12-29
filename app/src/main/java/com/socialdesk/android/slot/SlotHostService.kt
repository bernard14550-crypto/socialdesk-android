package com.socialdesk.android.slot

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import java.io.File

/**
 * Service hôte d'un GeckoRuntime isolé, en FOREGROUND.
 * Chaque sous-classe vit dans son propre processus Android (:geckoN).
 *
 * Foreground = Android ne tue pas le processus quand l'app est en arrière-plan.
 * Une notification persistante par slot est obligatoire (Android 8+).
 */
open class SlotHostService : Service() {

    protected open val slotIndex: Int = 1
    private var runtime: GeckoRuntime? = null
    private var session: GeckoSession? = null
    private var profileId: String = "default"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        profileId = intent?.getStringExtra(EXTRA_PROFILE_ID) ?: "default_$slotIndex"
        val startUrl = intent?.getStringExtra(EXTRA_START_URL)

        // Foreground obligatoire AVANT de faire du travail long
        startForeground(
            NOTIF_ID_BASE + slotIndex,
            buildNotification("Slot $slotIndex — $profileId", "Démarrage…")
        )

        if (runtime == null) {
            val isolatedContext = createIsolatedContext(slotIndex)
            val settings = GeckoRuntimeSettings.Builder()
                .remoteDebuggingEnabled(false)
                .build()
            runtime = GeckoRuntime.create(isolatedContext, settings)
            Log.i(TAG, "Slot $slotIndex: runtime créé (profil=$profileId)")

            val sessionSettings = GeckoSessionSettings.Builder()
                .contextId("slot${slotIndex}_$profileId")
                .build()
            session = GeckoSession(sessionSettings).also { it.open(runtime!!) }

            if (!startUrl.isNullOrBlank()) {
                session?.loadUri(startUrl)
                Log.i(TAG, "Slot $slotIndex: URL chargée → $startUrl")
            }
            Log.i(TAG, "Slot $slotIndex: session ouverte")
        }
        // START_STICKY : Android relance le service si tué
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        try { session?.close() } catch (_: Throwable) {}
        session = null
        runtime = null
        Log.i(TAG, "Slot $slotIndex: arrêté")
    }

    private fun createIsolatedContext(idx: Int): Context {
        val base = applicationContext
        return object : ContextWrapper(base) {
            private val slotFilesDir by lazy { File(base.filesDir, "slot_$idx").apply { mkdirs() } }
            private val slotCacheDir by lazy { File(base.cacheDir, "slot_$idx").apply { mkdirs() } }
            override fun getFilesDir(): File = slotFilesDir
            override fun getCacheDir(): File = slotCacheDir
            override fun getDataDir(): File = slotFilesDir
        }
    }

    // ---------- Notifications ----------
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Profils actifs",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Notifications des slots GeckoView actifs" }
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CHANNEL_ID)
        else
            @Suppress("DEPRECATION") Notification.Builder(this)

        return builder
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val TAG = "SlotHost"
        const val EXTRA_PROFILE_ID = "profile_id"
        const val EXTRA_START_URL = "start_url"
        const val CHANNEL_ID = "socialdesk_slots"
        const val NOTIF_ID_BASE = 1000
    }
}

class Slot1Host : SlotHostService() { override val slotIndex: Int get() = 1 }
class Slot2Host : SlotHostService() { override val slotIndex: Int get() = 2 }
class Slot3Host : SlotHostService() { override val slotIndex: Int get() = 3 }
class Slot4Host : SlotHostService() { override val slotIndex: Int get() = 4 }
class Slot5Host : SlotHostService() { override val slotIndex: Int get() = 5 }
