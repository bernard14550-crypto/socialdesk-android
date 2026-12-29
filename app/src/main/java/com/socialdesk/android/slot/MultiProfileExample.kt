package com.socialdesk.android.slot

import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoView

/**
 * Exemple d'utilisation du ProfileSessionManager dans une Activity.
 * À adapter à votre code existant.
 *
 * UTILISATION :
 * 1. Créez le runtime et le manager dans onCreate()
 * 2. Appelez launchProfile() pour lancer plusieurs profils en parallèle
 * 3. Appelez switchToProfile() pour afficher un profil dans le GeckoView
 */
class MultiProfileExample(
    private val geckoView: GeckoView,
    private val runtime: GeckoRuntime
) {
    private val sessionManager = ProfileSessionManager(runtime)

    /**
     * Lance 3 profils simultanément en arrière-plan.
     */
    fun launchMultipleProfiles() {
        sessionManager.launchProfile("profile_1", "https://example.com")
        sessionManager.launchProfile("profile_2", "https://example.org")
        sessionManager.launchProfile("profile_3", "https://example.net")

        // Afficher le premier profil par défaut
        switchToProfile("profile_1")
    }

    /**
     * Bascule l'affichage vers un profil donné.
     */
    fun switchToProfile(profileId: String) {
        // Détache la session actuelle
        geckoView.releaseSession()

        // Récupère ou crée la session du profil cible
        val session = sessionManager.getOrCreateSession(profileId)

        // Attache la nouvelle session
        geckoView.setSession(session)
        sessionManager.launchProfile(profileId) // s'assure qu'il est marqué actif
    }

    /**
     * Ferme tous les profils. À appeler dans onDestroy().
     */
    fun cleanup() {
        sessionManager.closeAllSessions()
    }
}
