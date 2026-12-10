package com.pomodoro.focus.model

import androidx.compose.runtime.Immutable

enum class TaskCategory {
    Work,
    Study,
    Reading,
    Personal,
    Creative
}

@Immutable
data class PomodoroTask(
    val id: String,
    val title: String,
    val category: TaskCategory = TaskCategory.Work,
    val estimatedPomodoros: Int = DEFAULT_ESTIMATED_POMODOROS,
    val completedPomodoros: Int = 0,
    val isCompleted: Boolean = false,
    val createdAtEpochMs: Long = 0L
) {
    val isGoalReached: Boolean
        get() = completedPomodoros >= estimatedPomodoros

    companion object {
        const val MIN_ESTIMATED_POMODOROS = 1
        const val MAX_ESTIMATED_POMODOROS = 12
        const val DEFAULT_ESTIMATED_POMODOROS = 2
    }
}

@Immutable
data class CompletedSessionRecord(
    val id: String,
    val taskId: String?,
    val taskTitle: String?,
    val category: TaskCategory,
    val durationMinutes: Int,
    val completedAtEpochMs: Long
)

@Immutable
data class CategoryTimeSummary(
    val category: TaskCategory,
    val completedSessions: Int,
    val totalMinutes: Int,
    val shareFraction: Float
)

@Immutable
data class TaskTrackingSnapshot(
    val tasks: List<PomodoroTask> = emptyList(),
    val activeTaskId: String? = null,
    val sessionHistory: List<CompletedSessionRecord> = emptyList(),
    val selectedCategoryFilter: TaskCategory? = null
) {
    val activeTask: PomodoroTask?
        get() = activeTaskId?.let { id -> tasks.firstOrNull { it.id == id } }

    val filteredTasks: List<PomodoroTask>
        get() = if (selectedCategoryFilter == null) {
            tasks
        } else {
            tasks.filter { it.category == selectedCategoryFilter }
        }

    val totalCompletedSessions: Int
        get() = sessionHistory.size

    val totalFocusedMinutes: Int
        get() = sessionHistory.sumOf { it.durationMinutes }

    val categorySummaries: List<CategoryTimeSummary>
        get() {
            if (sessionHistory.isEmpty()) return emptyList()
            val totalMinutes = sessionHistory.sumOf { it.durationMinutes }.coerceAtLeast(1)
            return TaskCategory.entries
                .mapNotNull { category ->
                    val matching = sessionHistory.filter { it.category == category }
                    if (matching.isEmpty()) {
                        null
                    } else {
                        val minutes = matching.sumOf { it.durationMinutes }
                        CategoryTimeSummary(
                            category = category,
                            completedSessions = matching.size,
                            totalMinutes = minutes,
                            shareFraction = (minutes.toFloat() / totalMinutes.toFloat()).coerceIn(0f, 1f)
                        )
                    }
                }
                .sortedByDescending { it.totalMinutes }
        }
}

fun formatMinutesSummary(totalMinutes: Int): String {
    val safeMinutes = totalMinutes.coerceAtLeast(0)
    val hours = safeMinutes / 60
    val minutes = safeMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes}m"
    }
}
