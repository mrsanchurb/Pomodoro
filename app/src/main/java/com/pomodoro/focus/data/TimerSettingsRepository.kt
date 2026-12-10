package com.pomodoro.focus.data

import android.content.Context
import android.content.SharedPreferences
import com.pomodoro.focus.model.TimerSettings

interface TimerSettingsRepository {
    fun loadSettings(): TimerSettings
    fun saveSettings(settings: TimerSettings)
}

class SharedPrefsTimerSettingsRepository(context: Context) : TimerSettingsRepository {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun loadSettings(): TimerSettings {
        val loaded = TimerSettings(
            workDurationMinutes = prefs.getInt(
                KEY_WORK_MINUTES,
                TimerSettings.DEFAULT_WORK_MINUTES
            ),
            shortBreakDurationMinutes = prefs.getInt(
                KEY_SHORT_BREAK_MINUTES,
                TimerSettings.DEFAULT_SHORT_BREAK_MINUTES
            ),
            longBreakDurationMinutes = prefs.getInt(
                KEY_LONG_BREAK_MINUTES,
                TimerSettings.DEFAULT_LONG_BREAK_MINUTES
            ),
            autoStartNextSession = prefs.getBoolean(
                KEY_AUTO_START,
                TimerSettings.DEFAULT_AUTO_START
            )
        )
        return loaded.sanitized()
    }

    override fun saveSettings(settings: TimerSettings) {
        val safe = settings.sanitized()
        prefs.edit()
            .putInt(KEY_WORK_MINUTES, safe.workDurationMinutes)
            .putInt(KEY_SHORT_BREAK_MINUTES, safe.shortBreakDurationMinutes)
            .putInt(KEY_LONG_BREAK_MINUTES, safe.longBreakDurationMinutes)
            .putBoolean(KEY_AUTO_START, safe.autoStartNextSession)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "pomodoro_timer_settings"
        private const val KEY_WORK_MINUTES = "work_duration_minutes"
        private const val KEY_SHORT_BREAK_MINUTES = "short_break_duration_minutes"
        private const val KEY_LONG_BREAK_MINUTES = "long_break_duration_minutes"
        private const val KEY_AUTO_START = "auto_start_next_session"
    }
}
