package com.socialdesk.android.slot

import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings

/**
 * Gestionnaire de sessions multi-profils.
 * Permet de lancer plusieurs profils simultanément et de basculer entre eux.
 * L'isolation des données est assurée par un contextId unique par profil.
 */
class ProfileSessionManager(private val runtime: GeckoRuntime) {

    // Map : profileId -> GeckoSession
    private val sessions = mutableMapOf<String, GeckoSession>()

    // Ensemble des profils actuellement "lancés" (ouverts)
    private val activeProfiles = mutableSetOf<String>()

    /**
     * Crée ou récupère la session GeckoView pour un profil donné.
     * Chaque profil a un contextId unique garantissant l'isolation des cookies,
     * localStorage, cache, etc.
     */
    fun getOrCreateSession(profileId: String): GeckoSession {
        return sessions.getOrPut(profileId) {
            val settings = GeckoSessionSettings.Builder()
                .contextId(profileId) // <-- Clé de l'isolation
                .build()
            GeckoSession(settings).apply {
                open(runtime)
            }
        }
    }

    /**
     * Lance un profil en arrière-plan sans l'afficher immédiatement.
     */
    fun launchProfile(profileId: String, initialUrl: String? = null) {
        val session = getOrCreateSession(profileId)
        activeProfiles.add(profileId)
        if (!initialUrl.isNullOrBlank()) {
            session.loadUri(initialUrl)
        }
    }

    /**
     * Ferme la session d'un profil et libère ses ressources.
     */
    fun closeProfile(profileId: String) {
        sessions.remove(profileId)?.close()
        activeProfiles.remove(profileId)
    }

    /**
     * Ferme toutes les sessions. À appeler dans onDestroy().
     */
    fun closeAllSessions() {
        sessions.values.forEach { it.close() }
        sessions.clear()
        activeProfiles.clear()
    }

    /** Retourne les IDs des profils actuellement actifs. */
    fun getActiveProfileIds(): Set<String> = activeProfiles.toSet()

    /** Retourne la session d'un profil s'il existe. */
    fun getSession(profileId: String): GeckoSession? = sessions[profileId]
}
