package com.socialdesk.android.tasks

import android.content.Context
import org.json.JSONArray

enum class ProfileWorkState {
    READY, OPENING, SESSION_OPEN, PAUSED, ERROR
}

/**
 * Stores observable orchestration state only. It does not perform social interactions.
 */
class ProfileTaskCoordinator(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "socialdesk_runtime",
        Context.MODE_PRIVATE
    )

    fun setState(profileId: String, state: ProfileWorkState) {
        prefs.edit().putString("state_$profileId", state.name).apply()
        log("$profileId : ${state.name}")
    }

    fun getState(profileId: String): ProfileWorkState {
        val raw = prefs.getString("state_$profileId", ProfileWorkState.READY.name)
        return runCatching { ProfileWorkState.valueOf(raw ?: ProfileWorkState.READY.name) }
            .getOrDefault(ProfileWorkState.READY)
    }

    @Synchronized
    fun log(message: String) {
        val entries = runCatching {
            val json = JSONArray(prefs.getString("activity_log", "[]") ?: "[]")
            (0 until json.length()).map { json.optString(it) }
        }.getOrDefault(emptyList())

        val updated = (entries + "${System.currentTimeMillis()} · $message").takeLast(MAX_LOGS)
        val json = JSONArray()
        updated.forEach { entry -> json.put(entry) }
        prefs.edit().putString("activity_log", json.toString()).apply()
    }

    fun getLogs(): List<String> = runCatching {
        val json = JSONArray(prefs.getString("activity_log", "[]") ?: "[]")
        (0 until json.length()).map { json.optString(it) }.reversed()
    }.getOrDefault(emptyList())

    companion object {
        private const val MAX_LOGS = 200
    }
}
