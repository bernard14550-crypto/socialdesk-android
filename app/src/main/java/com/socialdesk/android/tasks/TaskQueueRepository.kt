package com.socialdesk.android.tasks

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class TaskQueueRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "socialdesk_task_queue",
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun getAll(): List<PrSocialTask> {
        val raw = prefs.getString(KEY_TASKS, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                runCatching { fromJson(array.getJSONObject(index)) }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun addFromText(raw: String): List<PrSocialTask> {
        val current = getAll().toMutableList()
        val added = PrSocialTaskParser.parseMany(raw)
        current.addAll(added)
        save(current.takeLast(MAX_TASKS))
        return added
    }

    @Synchronized
    fun assignQueued(profileIds: List<String>): List<PrSocialTask> {
        if (profileIds.isEmpty()) return emptyList()
        val tasks = getAll().toMutableList()
        var cursor = tasks.count { it.assignedProfileId != null } % profileIds.size
        val changed = mutableListOf<PrSocialTask>()

        tasks.indices.forEach { index ->
            val task = tasks[index]
            if (task.status == TaskStatus.QUEUED && task.assignedProfileId == null) {
                val profileId = profileIds[cursor % profileIds.size]
                cursor++
                val assigned = task.copy(
                    assignedProfileId = profileId,
                    status = TaskStatus.REVIEW_REQUIRED,
                    updatedAt = System.currentTimeMillis(),
                    note = "Attribuée automatiquement ; validation utilisateur requise."
                )
                tasks[index] = assigned
                changed += assigned
            }
        }
        save(tasks)
        return changed
    }

    @Synchronized
    fun updateStatus(taskId: String, status: TaskStatus, note: String = ""): Boolean {
        val tasks = getAll().toMutableList()
        val index = tasks.indexOfFirst { it.id == taskId }
        if (index < 0) return false
        tasks[index] = tasks[index].copy(
            status = status,
            updatedAt = System.currentTimeMillis(),
            note = note
        )
        save(tasks)
        return true
    }

    @Synchronized
    fun remove(taskId: String) {
        save(getAll().filterNot { it.id == taskId })
    }

    private fun save(tasks: List<PrSocialTask>) {
        val array = JSONArray()
        tasks.forEach { array.put(toJson(it)) }
        prefs.edit().putString(KEY_TASKS, array.toString()).apply()
    }

    private fun toJson(task: PrSocialTask) = JSONObject().apply {
        put("id", task.id)
        put("title", task.title)
        put("kind", task.kind)
        put("targetUrl", task.targetUrl)
        put("assignedProfileId", task.assignedProfileId)
        put("status", task.status.name)
        put("requiresProof", task.requiresProof)
        put("createdAt", task.createdAt)
        put("updatedAt", task.updatedAt)
        put("note", task.note)
        put("targetLabel", task.targetLabel)
        put("rewardUsd", task.rewardUsd)
    }

    private fun fromJson(json: JSONObject) = PrSocialTask(
        id = json.getString("id"),
        title = json.getString("title"),
        kind = json.optString("kind", "OTHER"),
        targetUrl = json.optString("targetUrl").takeIf { it.isNotBlank() && it != "null" },
        assignedProfileId = json.optString("assignedProfileId")
            .takeIf { it.isNotBlank() && it != "null" },
        status = runCatching { TaskStatus.valueOf(json.optString("status")) }
            .getOrDefault(TaskStatus.QUEUED),
        requiresProof = json.optBoolean("requiresProof"),
        createdAt = json.optLong("createdAt"),
        updatedAt = json.optLong("updatedAt"),
        note = json.optString("note"),
        targetLabel = json.optString("targetLabel").takeIf { it.isNotBlank() && it != "null" },
        rewardUsd = json.optDouble("rewardUsd", 0.0)
    )

    companion object {
        private const val KEY_TASKS = "tasks_json"
        private const val MAX_TASKS = 500
    }
}
