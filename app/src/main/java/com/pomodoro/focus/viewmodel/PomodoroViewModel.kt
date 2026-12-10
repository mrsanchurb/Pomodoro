package com.pomodoro.focus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.pomodoro.focus.engine.PomodoroTimerEngine
import com.pomodoro.focus.model.PomodoroUiState
import com.pomodoro.focus.model.TimerSettings
import kotlinx.coroutines.flow.StateFlow

class PomodoroViewModel(
    private val timerEngine: PomodoroTimerEngine
) : ViewModel() {

    val uiState: StateFlow<PomodoroUiState> = timerEngine.uiState

    fun onPrimaryAction() = timerEngine.onPrimaryAction()

    fun startOrResume() = timerEngine.startOrResume()

    fun pause() = timerEngine.pause()

    fun reset() = timerEngine.reset()

    fun skip() = timerEngine.skip()

    fun updateWorkDuration(minutes: Int) = timerEngine.updateWorkDuration(minutes)

    fun updateShortBreakDuration(minutes: Int) = timerEngine.updateShortBreakDuration(minutes)

    fun updateLongBreakDuration(minutes: Int) = timerEngine.updateLongBreakDuration(minutes)

    fun updateAutoStartNextSession(enabled: Boolean) =
        timerEngine.updateAutoStartNextSession(enabled)

    fun updateSettings(settings: TimerSettings) = timerEngine.updateSettings(settings)

    fun restoreDefaultSettings() = timerEngine.restoreDefaultSettings()

    companion object {
        fun factory(timerEngine: PomodoroTimerEngine): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(PomodoroViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return PomodoroViewModel(timerEngine = timerEngine) as T
                }
            }
    }
}
