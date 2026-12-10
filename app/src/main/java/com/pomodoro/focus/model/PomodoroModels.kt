package com.pomodoro.focus.model

import androidx.compose.runtime.Immutable
import java.util.Locale

enum class TimerPhase(val durationSeconds: Int) {
    Work(durationSeconds = 25 * 60),
    Break(durationSeconds = 5 * 60);

    fun next(): TimerPhase = when (this) {
        Work -> Break
        Break -> Work
    }
}

enum class TimerStatus {
    Idle,
    Running,
    Paused
}

@Immutable
data class PomodoroUiState(
    val phase: TimerPhase = TimerPhase.Work,
    val remainingSeconds: Int = TimerPhase.Work.durationSeconds,
    val status: TimerStatus = TimerStatus.Idle,
    val taskTracking: TaskTrackingSnapshot = TaskTrackingSnapshot()
) {
    val activeTask: PomodoroTask?
        get() = taskTracking.activeTask

    val progress: Float
        get() = (remainingSeconds.toFloat() / phase.durationSeconds.toFloat()).coerceIn(0f, 1f)

    val formattedTime: String
        get() = formatTimerSeconds(remainingSeconds)

    val isResetAvailable: Boolean
        get() = status != TimerStatus.Idle ||
            remainingSeconds != phase.durationSeconds ||
            phase != TimerPhase.Work
}

fun formatTimerSeconds(totalSeconds: Int, locale: Locale = Locale.getDefault()): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val minutes = safeSeconds / 60
    val seconds = safeSeconds % 60
    return String.format(locale, "%02d:%02d", minutes, seconds)
}
