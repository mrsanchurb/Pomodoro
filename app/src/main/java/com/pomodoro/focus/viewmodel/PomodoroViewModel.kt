package com.pomodoro.focus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pomodoro.focus.model.PomodoroUiState
import com.pomodoro.focus.model.TimerPhase
import com.pomodoro.focus.model.TimerStatus
import com.pomodoro.focus.notification.TimerNotifier
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PomodoroViewModel(
    private val timerNotifier: TimerNotifier,
    private val tickIntervalMs: Long = DEFAULT_TICK_INTERVAL_MS
) : ViewModel() {

    private val _uiState = MutableStateFlow(PomodoroUiState())
    val uiState: StateFlow<PomodoroUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null

    fun onPrimaryAction() {
        when (_uiState.value.status) {
            TimerStatus.Running -> pause()
            TimerStatus.Idle, TimerStatus.Paused -> startOrResume()
        }
    }

    fun startOrResume() {
        if (_uiState.value.status == TimerStatus.Running && countdownJob?.isActive == true) {
            return
        }

        _uiState.update { it.copy(status = TimerStatus.Running) }

        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            while (isActive) {
                delay(tickIntervalMs)

                val current = _uiState.value
                if (current.status != TimerStatus.Running) break

                val nextRemaining = current.remainingSeconds - 1
                if (nextRemaining > 0) {
                    _uiState.value = current.copy(remainingSeconds = nextRemaining)
                } else {
                    val completedPhase = current.phase
                    val nextPhase = completedPhase.next()
                    timerNotifier.showSessionCompleteNotification(completedPhase)
                    _uiState.value = PomodoroUiState(
                        phase = nextPhase,
                        remainingSeconds = nextPhase.durationSeconds,
                        status = TimerStatus.Running
                    )
                }
            }
        }
    }

    fun pause() {
        countdownJob?.cancel()
        countdownJob = null
        _uiState.update { state ->
            if (state.status == TimerStatus.Running) {
                state.copy(status = TimerStatus.Paused)
            } else {
                state
            }
        }
    }

    fun reset() {
        countdownJob?.cancel()
        countdownJob = null
        _uiState.update { state ->
            val targetPhase = if (
                state.phase == TimerPhase.Break &&
                state.status == TimerStatus.Idle &&
                state.remainingSeconds == TimerPhase.Break.durationSeconds
            ) {
                TimerPhase.Work
            } else {
                state.phase
            }

            PomodoroUiState(
                phase = targetPhase,
                remainingSeconds = targetPhase.durationSeconds,
                status = TimerStatus.Idle
            )
        }
    }

    override fun onCleared() {
        countdownJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val DEFAULT_TICK_INTERVAL_MS = 1_000L

        fun factory(timerNotifier: TimerNotifier): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(PomodoroViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return PomodoroViewModel(timerNotifier = timerNotifier) as T
                }
            }
    }
}
