package com.pomodoro.focus.data

import android.content.Context
import android.content.SharedPreferences
import com.pomodoro.focus.model.CompletedSessionRecord
import com.pomodoro.focus.model.PomodoroTask
import com.pomodoro.focus.model.TaskCategory
import com.pomodoro.focus.model.TaskTrackingSnapshot
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

interface TaskTrackingRepository {
    fun loadSnapshot(): TaskTrackingSnapshot
    fun saveSnapshot(snapshot: TaskTrackingSnapshot)
}

class SharedPrefsTaskTrackingRepository(context: Context) : TaskTrackingRepository {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun loadSnapshot(): TaskTrackingSnapshot {
        val tasks = parseTasks(prefs.getString(KEY_TASKS_JSON, null))
        val history = parseSessionHistory(prefs.getString(KEY_SESSIONS_JSON, null))
        val savedActiveId = prefs.getString(KEY_ACTIVE_TASK_ID, null)
        val validActiveId = savedActiveId?.takeIf { id -> tasks.any { it.id == id } }

        return TaskTrackingSnapshot(
            tasks = tasks,
            activeTaskId = validActiveId,
            sessionHistory = history
        )
    }

    override fun saveSnapshot(snapshot: TaskTrackingSnapshot) {
        val trimmedHistory = snapshot.sessionHistory.take(MAX_STORED_SESSIONS)
        prefs.edit()
            .putString(KEY_TASKS_JSON, serializeTasks(snapshot.tasks))
            .putString(KEY_SESSIONS_JSON, serializeSessionHistory(trimmedHistory))
            .putString(KEY_ACTIVE_TASK_ID, snapshot.activeTaskId)
            .apply()
    }

    private fun serializeTasks(tasks: List<PomodoroTask>): String {
        val array = JSONArray()
        for (task in tasks) {
            val obj = JSONObject()
                .put("id", task.id)
                .put("title", task.title)
                .put("category", task.category.name)
                .put("estimatedPomodoros", task.estimatedPomodoros)
                .put("completedPomodoros", task.completedPomodoros)
                .put("isCompleted", task.isCompleted)
                .put("createdAtEpochMs", task.createdAtEpochMs)
            array.put(obj)
        }
        return array.toString()
    }

    private fun parseTasks(rawJson: String?): List<PomodoroTask> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(rawJson)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                    val title = obj.optString("title", "").trim().takeIf { it.isNotBlank() } ?: continue
                    val category = parseCategory(obj.optString("category", TaskCategory.Work.name))
                    val estimated = obj.optInt(
                        "estimatedPomodoros",
                        PomodoroTask.DEFAULT_ESTIMATED_POMODOROS
                    ).coerceIn(
                        PomodoroTask.MIN_ESTIMATED_POMODOROS,
                        PomodoroTask.MAX_ESTIMATED_POMODOROS
                    )
                    val completed = obj.optInt("completedPomodoros", 0).coerceAtLeast(0)
                    val isCompleted = obj.optBoolean("isCompleted", false)
                    val createdAt = obj.optLong("createdAtEpochMs", 0L)
                    add(
                        PomodoroTask(
                            id = id,
                            title = title,
                            category = category,
                            estimatedPomodoros = estimated,
                            completedPomodoros = completed,
                            isCompleted = isCompleted,
                            createdAtEpochMs = createdAt
                        )
                    )
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun serializeSessionHistory(history: List<CompletedSessionRecord>): String {
        val array = JSONArray()
        for (record in history) {
            val obj = JSONObject()
                .put("id", record.id)
                .put("taskId", record.taskId ?: JSONObject.NULL)
                .put("taskTitle", record.taskTitle ?: JSONObject.NULL)
                .put("category", record.category.name)
                .put("durationMinutes", record.durationMinutes)
                .put("completedAtEpochMs", record.completedAtEpochMs)
            array.put(obj)
        }
        return array.toString()
    }

    private fun parseSessionHistory(rawJson: String?): List<CompletedSessionRecord> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(rawJson)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").takeIf { it.isNotBlank() } ?: continue
                    val taskId = if (obj.isNull("taskId")) null else obj.optString("taskId", "").ifBlank { null }
                    val taskTitle = if (obj.isNull("taskTitle")) null else obj.optString("taskTitle", "").ifBlank { null }
                    val category = parseCategory(obj.optString("category", TaskCategory.Work.name))
                    val durationMinutes = obj.optInt("durationMinutes", 25).coerceAtLeast(1)
                    val completedAt = obj.optLong("completedAtEpochMs", 0L)
                    add(
                        CompletedSessionRecord(
                            id = id,
                            taskId = taskId,
                            taskTitle = taskTitle,
                            category = category,
                            durationMinutes = durationMinutes,
                            completedAtEpochMs = completedAt
                        )
                    )
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun parseCategory(name: String): TaskCategory {
        return TaskCategory.entries.firstOrNull { it.name == name } ?: TaskCategory.Work
    }

    companion object {
        private const val PREFS_NAME = "pomodoro_task_tracking"
        private const val KEY_TASKS_JSON = "tasks_json"
        private const val KEY_SESSIONS_JSON = "session_history_json"
        private const val KEY_ACTIVE_TASK_ID = "active_task_id"
        private const val MAX_STORED_SESSIONS = 500
    }
}
