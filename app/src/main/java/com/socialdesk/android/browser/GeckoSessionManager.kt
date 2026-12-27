package com.socialdesk.android.browser

import android.content.Context
import com.socialdesk.android.data.SocialProfile
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import java.util.concurrent.ConcurrentHashMap

/**
 * Owns one GeckoSession per profile for the lifetime of the app process.
 * A GeckoView is attached only to the profile currently shown by the UI.
 */
class GeckoSessionManager(context: Context) {
    private val runtime = GeckoRuntimeHolder.get(context)
    private val sessions = ConcurrentHashMap<String, GeckoSession>()
    private val loadedProfiles = ConcurrentHashMap.newKeySet<String>()

    @Synchronized
    fun getOrCreate(profile: SocialProfile): GeckoSession {
        return sessions[profile.id] ?: run {
            val settings = GeckoSessionSettings.Builder()
                .contextId(profile.id)
                .usePrivateMode(false)
                .useTrackingProtection(true)
                .build()

            GeckoSession(settings).also { session ->
                session.open(runtime)
                sessions[profile.id] = session
            }
        }
    }

    /**
     * Opens all ten isolated profile sessions and loads each profile's last page.
     * Background JavaScript execution is still subject to Android and GeckoView lifecycle limits.
     */
    @Synchronized
    fun openAll(profiles: List<SocialProfile>) {
        profiles.forEach { profile ->
            val session = getOrCreate(profile)
            if (loadedProfiles.add(profile.id)) {
                session.loadUri(profile.lastUrl)
            }
        }
    }

    @Synchronized
    fun load(profile: SocialProfile, url: String) {
        val session = getOrCreate(profile)
        loadedProfiles.add(profile.id)
        session.loadUri(url)
    }

    fun isOpen(profileId: String): Boolean = sessions.containsKey(profileId)

    fun openCount(): Int = sessions.size

    @Synchronized
    fun closeProfile(profileId: String) {
        sessions.remove(profileId)?.close()
        loadedProfiles.remove(profileId)
    }

    @Synchronized
    fun closeAll() {
        sessions.values.forEach { it.close() }
        sessions.clear()
        loadedProfiles.clear()
    }

    companion object {
        @Volatile private var instance: GeckoSessionManager? = null

        fun get(context: Context): GeckoSessionManager =
            instance ?: synchronized(this) {
                instance ?: GeckoSessionManager(context.applicationContext).also { instance = it }
            }
    }
}
