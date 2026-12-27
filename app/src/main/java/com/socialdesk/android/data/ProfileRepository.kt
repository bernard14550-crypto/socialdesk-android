package com.socialdesk.android.data

import android.content.Context
import java.util.UUID

class ProfileRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "socialdesk_profiles",
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun ensureTenProfiles(): List<SocialProfile> {
        val existing = readProfiles()
        val existingById = existing.associateBy { it.id }
        val result = (1..10).map { index ->
            val old = existingById["b$index"]
            if (old != null) {
                // Keep the old context ID so existing cookies and site data remain attached.
                old.copy(name = "b$index")
            } else {
                SocialProfile(
                    id = "b$index",
                    name = "b$index",
                    lastUrl = DEFAULT_TASKS_URL
                )
            }
        }
        saveProfiles(result)
        return result
    }

    @Synchronized
    fun getProfiles(): List<SocialProfile> = readProfiles()

    @Synchronized
    fun saveLastUrl(profileId: String, url: String) {
        prefs.edit().putString("profile_url_$profileId", url).apply()
    }

    @Synchronized
    private fun readProfiles(): List<SocialProfile> {
        val orderedIds = prefs.getString("profile_order", null)
            ?.split("|")
            ?.filter { it.isNotBlank() }
            ?: prefs.getStringSet("profile_ids", emptySet())
                ?.toList()
                ?.sorted()
                .orEmpty()

        return orderedIds.mapNotNull { id ->
            val name = prefs.getString("profile_name_$id", null) ?: return@mapNotNull null
            val url = prefs.getString("profile_url_$id", DEFAULT_TASKS_URL) ?: DEFAULT_TASKS_URL
            SocialProfile(id, name, url)
        }
    }

    @Synchronized
    private fun saveProfiles(profiles: List<SocialProfile>) {
        val editor = prefs.edit()
            .putStringSet("profile_ids", profiles.map { it.id }.toSet())
            .putString("profile_order", profiles.joinToString("|") { it.id })

        profiles.forEach { profile ->
            editor.putString("profile_name_${profile.id}", profile.name)
            editor.putString("profile_url_${profile.id}", profile.lastUrl)
        }
        editor.apply()
    }

    companion object {
        const val DEFAULT_TASKS_URL = "https://pr.social/tasks?net=instagram"
    }
}
