package com.socialdesk.android

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SocialProfile(
    val id: String,
    val name: String,
    var enabled: Boolean = true
)

data class ProfileStats(
    val profileId: String,
    var balance: Double = 0.0,
    var validated: Int = 0,
    var verifying: Int = 0,
    var rejected: Int = 0,
    var inProgress: Int = 0,
    var todayGain: Double = 0.0,
    var todayCount: Int = 0,
    var tasksDoneTotal: Int = 0,
    var tasksDoneThisRun: Int = 0,
    var lastStatus: String = "Prêt",
    var lastUpdate: Long = 0L
)

class AppState(private val context: Context) {
    private val prefs = context.getSharedPreferences("socialdesk_state_v3", Context.MODE_PRIVATE)

    val profiles = mutableStateListOf<SocialProfile>()
    val stats = mutableStateListOf<ProfileStats>()

    val currentProfileId = mutableStateOf<String?>(null)
    val isRunning = mutableStateOf(false)
    val isPaused = mutableStateOf(false)
    val batchMode = mutableStateOf(false)
    val batchIndex = mutableStateOf(0)
    val batchTotal = mutableStateOf(0)
    val statusText = mutableStateOf("Prêt")
    val tasksPerProfile = mutableStateOf(5)
    val delayBetweenProfilesSec = mutableStateOf(15)
    val logs = mutableStateListOf<String>()

    val globalBalance: Double get() = stats.sumOf { it.balance }
    val globalValidated: Int get() = stats.sumOf { it.validated }
    val globalVerifying: Int get() = stats.sumOf { it.verifying }
    val globalRejected: Int get() = stats.sumOf { it.rejected }
    val globalTodayGain: Double get() = stats.sumOf { it.todayGain }

    init {
        load()
    }

    private fun load() {
        val hasSavedProfiles = prefs.contains("profiles_json")
        val profilesJson = prefs.getString("profiles_json", null)
        if (!profilesJson.isNullOrEmpty()) {
            try {
                val arr = JSONArray(profilesJson)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    profiles.add(
                        SocialProfile(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            } catch (_: Exception) {}
        }

        // Migration anciens profils si présents
        if (profiles.isEmpty() && !hasSavedProfiles) {
            val oldPrefs = context.getSharedPreferences("socialdesk_profiles", Context.MODE_PRIVATE)
            val oldIds = oldPrefs.getStringSet("profile_ids", emptySet()).orEmpty()
            for (id in oldIds) {
                val name = oldPrefs.getString("profile_name_$id", null) ?: continue
                profiles.add(SocialProfile(id, name, true))
            }
        }

        // Initialisation unique : ne jamais recréer les profils supprimés.
        if (profiles.isEmpty() && !hasSavedProfiles) {
            for (i in 1..10) {
                val id = "sd_" + java.util.UUID.randomUUID().toString()
                profiles.add(SocialProfile(id, "Profil %02d".format(i), true))
            }
        }

        val statsJson = prefs.getString("stats_json", null)
        if (!statsJson.isNullOrEmpty()) {
            try {
                val arr = JSONArray(statsJson)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    stats.add(
                        ProfileStats(
                            profileId = o.getString("profileId"),
                            balance = o.optDouble("balance", 0.0),
                            validated = o.optInt("validated", 0),
                            verifying = o.optInt("verifying", 0),
                            rejected = o.optInt("rejected", 0),
                            inProgress = o.optInt("inProgress", 0),
                            todayGain = o.optDouble("todayGain", 0.0),
                            todayCount = o.optInt("todayCount", 0),
                            tasksDoneTotal = o.optInt("tasksDoneTotal", 0),
                            tasksDoneThisRun = o.optInt("tasksDoneThisRun", 0),
                            lastStatus = o.optString("lastStatus", "Prêt"),
                            lastUpdate = o.optLong("lastUpdate", 0L)
                        )
                    )
                }
            } catch (_: Exception) {}
        }

        for (p in profiles) ensureStats(p.id)
        save()
    }

    fun ensureStats(profileId: String): ProfileStats {
        val existing = stats.firstOrNull { it.profileId == profileId }
        if (existing != null) return existing
        val created = ProfileStats(profileId)
        stats.add(created)
        return created
    }

    fun getStats(profileId: String): ProfileStats = ensureStats(profileId)

    fun updateStats(profileId: String, transform: (ProfileStats) -> ProfileStats) {
        val idx = stats.indexOfFirst { it.profileId == profileId }
        if (idx >= 0) {
            stats[idx] = transform(stats[idx])
        } else {
            stats.add(transform(ProfileStats(profileId)))
        }
        save()
    }

    fun addLog(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        logs.add(0, "[$time] $message")
        while (logs.size > 200) logs.removeAt(logs.size - 1)
    }

    fun addProfile(name: String) {
        val clean = name.trim()
        if (clean.isEmpty() || profiles.any { it.name.equals(clean, true) }) return
        val id = "sd_" + java.util.UUID.randomUUID().toString()
        profiles.add(SocialProfile(id, clean, true))
        ensureStats(id)
        save()
    }

    fun renameProfile(id: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty() || profiles.any { it.id != id && it.name.equals(clean, true) }) return
        val idx = profiles.indexOfFirst { it.id == id }
        if (idx >= 0) {
            profiles[idx] = profiles[idx].copy(name = clean)
            save()
        }
    }

    fun removeProfile(id: String) {
        profiles.removeAll { it.id == id }
        stats.removeAll { it.profileId == id }
        if (currentProfileId.value == id) currentProfileId.value = null
        save()
    }

    fun exportProfileJson(profileId: String): String? {
        val profile = profiles.firstOrNull { it.id == profileId } ?: return null
        val st = getStats(profileId)
        return JSONObject().apply {
            put("format", "socialdesk-profile")
            put("version", 1)
            put("profile", JSONObject().apply {
                put("name", profile.name)
                put("enabled", profile.enabled)
            })
            put("stats", JSONObject().apply {
                put("balance", st.balance)
                put("validated", st.validated)
                put("verifying", st.verifying)
                put("rejected", st.rejected)
                put("inProgress", st.inProgress)
                put("todayGain", st.todayGain)
                put("todayCount", st.todayCount)
                put("tasksDoneTotal", st.tasksDoneTotal)
                put("lastStatus", st.lastStatus)
                put("lastUpdate", st.lastUpdate)
            })
        }.toString(2)
    }

    fun importProfileJson(json: String): String {
        val root = JSONObject(json)
        require(root.optString("format") == "socialdesk-profile") { "Fichier non reconnu." }
        require(root.optInt("version", -1) == 1) { "Version de profil non prise en charge." }
        val profileJson = root.getJSONObject("profile")
        val name = profileJson.optString("name").trim()
        require(name.isNotEmpty()) { "Le nom du profil est manquant." }
        require(profiles.none { it.name.equals(name, ignoreCase = true) }) {
            "Un profil portant déjà ce nom existe."
        }

        // Un nouvel identifiant crée un contexte GeckoView propre : aucune session/cookie n'est importé.
        val id = "sd_" + java.util.UUID.randomUUID().toString()
        profiles.add(SocialProfile(id, name, profileJson.optBoolean("enabled", true)))
        val importedStats = root.optJSONObject("stats")
        if (importedStats != null) {
            stats.add(ProfileStats(
                profileId = id,
                balance = importedStats.optDouble("balance", 0.0),
                validated = importedStats.optInt("validated", 0),
                verifying = importedStats.optInt("verifying", 0),
                rejected = importedStats.optInt("rejected", 0),
                inProgress = importedStats.optInt("inProgress", 0),
                todayGain = importedStats.optDouble("todayGain", 0.0),
                todayCount = importedStats.optInt("todayCount", 0),
                tasksDoneTotal = importedStats.optInt("tasksDoneTotal", 0),
                lastStatus = importedStats.optString("lastStatus", "Profil importé"),
                lastUpdate = importedStats.optLong("lastUpdate", 0L)
            ))
        } else {
            ensureStats(id)
        }
        save()
        return name
    }

    fun setProfileEnabled(id: String, enabled: Boolean) {
        val idx = profiles.indexOfFirst { it.id == id }
        if (idx >= 0) {
            profiles[idx] = profiles[idx].copy(enabled = enabled)
            save()
        }
    }

    fun save() {
        try {
            val pArr = JSONArray()
            for (p in profiles) {
                pArr.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("enabled", p.enabled)
                })
            }
            val sArr = JSONArray()
            for (s in stats) {
                sArr.put(JSONObject().apply {
                    put("profileId", s.profileId)
                    put("balance", s.balance)
                    put("validated", s.validated)
                    put("verifying", s.verifying)
                    put("rejected", s.rejected)
                    put("inProgress", s.inProgress)
                    put("todayGain", s.todayGain)
                    put("todayCount", s.todayCount)
                    put("tasksDoneTotal", s.tasksDoneTotal)
                    put("tasksDoneThisRun", s.tasksDoneThisRun)
                    put("lastStatus", s.lastStatus)
                    put("lastUpdate", s.lastUpdate)
                })
            }
            prefs.edit()
                .putString("profiles_json", pArr.toString())
                .putString("stats_json", sArr.toString())
                .apply()
        } catch (_: Exception) {}
    }
}
