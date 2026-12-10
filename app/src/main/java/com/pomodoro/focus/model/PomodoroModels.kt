package com.pomodoro.focus.model

import androidx.compose.runtime.Immutable
import java.util.Locale

enum class TimerPhase {
    Work,
    ShortBreak,
    LongBreak
}

enum class TimerStatus {
    Idle,
    Running,
    Paused
}

@Immutable
data class TimerSettings(
    val workDurationMinutes: Int = DEFAULT_WORK_MINUTES,
    val shortBreakDurationMinutes: Int = DEFAULT_SHORT_BREAK_MINUTES,
    val longBreakDurationMinutes: Int = DEFAULT_LONG_BREAK_MINUTES,
    val autoStartNextSession: Boolean = DEFAULT_AUTO_START
) {
    fun durationSecondsFor(phase: TimerPhase): Int = when (phase) {
        TimerPhase.Work -> workDurationMinutes * SECONDS_PER_MINUTE
        TimerPhase.ShortBreak -> shortBreakDurationMinutes * SECONDS_PER_MINUTE
        TimerPhase.LongBreak -> longBreakDurationMinutes * SECONDS_PER_MINUTE
    }

    fun sanitized(): TimerSettings = copy(
        workDurationMinutes = workDurationMinutes.coerceIn(MIN_WORK_MINUTES, MAX_WORK_MINUTES),
        shortBreakDurationMinutes = shortBreakDurationMinutes.coerceIn(
            MIN_SHORT_BREAK_MINUTES,
            MAX_SHORT_BREAK_MINUTES
        ),
        longBreakDurationMinutes = longBreakDurationMinutes.coerceIn(
            MIN_LONG_BREAK_MINUTES,
            MAX_LONG_BREAK_MINUTES
        )
    )

    val isDefault: Boolean
        get() = this == TimerSettings()

    companion object {
        const val SECONDS_PER_MINUTE = 60
        const val SESSIONS_BEFORE_LONG_BREAK = 4

        const val DEFAULT_WORK_MINUTES = 25
        const val DEFAULT_SHORT_BREAK_MINUTES = 5
        const val DEFAULT_LONG_BREAK_MINUTES = 15
        const val DEFAULT_AUTO_START = true

        const val MIN_WORK_MINUTES = 1
        const val MAX_WORK_MINUTES = 90
        const val MIN_SHORT_BREAK_MINUTES = 1
        const val MAX_SHORT_BREAK_MINUTES = 30
        const val MIN_LONG_BREAK_MINUTES = 15
        const val MAX_LONG_BREAK_MINUTES = 30
    }
}

@Immutable
data class PomodoroUiState(
    val phase: TimerPhase = TimerPhase.Work,
    val remainingSeconds: Int = TimerSettings.DEFAULT_WORK_MINUTES * TimerSettings.SECONDS_PER_MINUTE,
    val totalDurationSeconds: Int = TimerSettings.DEFAULT_WORK_MINUTES * TimerSettings.SECONDS_PER_MINUTE,
    val status: TimerStatus = TimerStatus.Idle,
    val completedWorkSessionsInCycle: Int = 0,
    val sessionsPerCycle: Int = TimerSettings.SESSIONS_BEFORE_LONG_BREAK,
    val settings: TimerSettings = TimerSettings()
) {
    val progress: Float
        get() = if (totalDurationSeconds <= 0) {
            0f
        } else {
            (remainingSeconds.toFloat() / totalDurationSeconds.toFloat()).coerceIn(0f, 1f)
        }

    val formattedTime: String
        get() = formatTimerSeconds(remainingSeconds)

    val currentWorkSessionNumber: Int
        get() = when (phase) {
            TimerPhase.Work -> (completedWorkSessionsInCycle + 1).coerceAtMost(sessionsPerCycle)
            TimerPhase.ShortBreak -> completedWorkSessionsInCycle.coerceIn(1, sessionsPerCycle)
            TimerPhase.LongBreak -> sessionsPerCycle
        }

    val isResetAvailable: Boolean
        get() = status != TimerStatus.Idle ||
            remainingSeconds != totalDurationSeconds ||
            phase != TimerPhase.Work ||
            completedWorkSessionsInCycle > 0
}

fun formatTimerSeconds(totalSeconds: Int, locale: Locale = Locale.getDefault()): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val minutes = safeSeconds / 60
    val seconds = safeSeconds % 60
    return String.format(locale, "%02d:%02d", minutes, seconds)
}
