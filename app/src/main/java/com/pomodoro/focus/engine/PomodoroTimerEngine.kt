package com.pomodoro.focus.engine

import com.pomodoro.focus.data.TimerSettingsRepository
import com.pomodoro.focus.model.PomodoroUiState
import com.pomodoro.focus.model.TimerPhase
import com.pomodoro.focus.model.TimerSettings
import com.pomodoro.focus.model.TimerStatus
import com.pomodoro.focus.notification.SessionCompletionEvent
import com.pomodoro.focus.notification.TimerNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

fun interface ElapsedTimeProvider {
    fun elapsedRealtimeMs(): Long
}

interface TimerServiceController {
    fun startForegroundTimer()
    fun stopForegroundTimer()
}

class PomodoroTimerEngine(
    private val scope: CoroutineScope,
    private val timerNotifier: TimerNotifier,
    private val settingsRepository: TimerSettingsRepository,
    private val timeProvider: ElapsedTimeProvider,
    private val serviceController: TimerServiceController,
    private val tickIntervalMs: Long = DEFAULT_TICK_INTERVAL_MS
) {

    private val initialSettings = settingsRepository.loadSettings().sanitized()
    private val initialWorkSeconds = initialSettings.durationSecondsFor(TimerPhase.Work)

    private val _uiState = MutableStateFlow(
        PomodoroUiState(
            phase = TimerPhase.Work,
            remainingSeconds = initialWorkSeconds,
            totalDurationSeconds = initialWorkSeconds,
            status = TimerStatus.Idle,
            completedWorkSessionsInCycle = 0,
            sessionsPerCycle = TimerSettings.SESSIONS_BEFORE_LONG_BREAK,
            settings = initialSettings
        )
    )
    val uiState: StateFlow<PomodoroUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null
    private var remainingMillis: Long = initialWorkSeconds * MILLIS_PER_SECOND
    private var phaseEndElapsedMs: Long = 0L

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

        val current = _uiState.value
        if (current.status == TimerStatus.Idle) {
            remainingMillis = current.remainingSeconds * MILLIS_PER_SECOND
        } else if (remainingMillis <= 0L) {
            remainingMillis = current.remainingSeconds * MILLIS_PER_SECOND
        }

        timerNotifier.cancelCompletionNotification()
        phaseEndElapsedMs = timeProvider.elapsedRealtimeMs() + remainingMillis
        _uiState.update { it.copy(status = TimerStatus.Running) }
        serviceController.startForegroundTimer()
        launchCountdownLoop()
    }

    fun pause() {
        countdownJob?.cancel()
        countdownJob = null

        val current = _uiState.value
        if (current.status != TimerStatus.Running) return

        val remainingMs = (phaseEndElapsedMs - timeProvider.elapsedRealtimeMs()).coerceAtLeast(0L)
        remainingMillis = remainingMs
        val seconds = millisToCeilSeconds(remainingMs)

        _uiState.value = current.copy(
            remainingSeconds = seconds,
            status = TimerStatus.Paused
        )
    }

    fun reset() {
        countdownJob?.cancel()
        countdownJob = null

        val state = _uiState.value
        val settings = state.settings
        val isAtFullIdleDuration = state.status == TimerStatus.Idle &&
            state.remainingSeconds == state.totalDurationSeconds

        val (targetPhase, targetCompletedInCycle) = when {
            state.phase == TimerPhase.LongBreak && isAtFullIdleDuration -> {
                TimerPhase.Work to 0
            }
            state.phase == TimerPhase.ShortBreak && isAtFullIdleDuration -> {
                TimerPhase.Work to state.completedWorkSessionsInCycle
            }
            state.phase == TimerPhase.Work && isAtFullIdleDuration && state.completedWorkSessionsInCycle > 0 -> {
                TimerPhase.Work to 0
            }
            else -> {
                state.phase to state.completedWorkSessionsInCycle
            }
        }

        val targetSeconds = settings.durationSecondsFor(targetPhase)
        remainingMillis = targetSeconds * MILLIS_PER_SECOND

        _uiState.value = state.copy(
            phase = targetPhase,
            remainingSeconds = targetSeconds,
            totalDurationSeconds = targetSeconds,
            status = TimerStatus.Idle,
            completedWorkSessionsInCycle = targetCompletedInCycle
        )
        serviceController.stopForegroundTimer()
    }

    fun skip() {
        countdownJob?.cancel()
        countdownJob = null

        val current = _uiState.value
        val wasRunning = current.status == TimerStatus.Running
        val settings = current.settings

        val (nextPhase, nextCompletedInCycle) = when (current.phase) {
            TimerPhase.Work -> TimerPhase.ShortBreak to current.completedWorkSessionsInCycle
            TimerPhase.ShortBreak -> TimerPhase.Work to current.completedWorkSessionsInCycle
            TimerPhase.LongBreak -> TimerPhase.Work to 0
        }

        val nextDurationSeconds = settings.durationSecondsFor(nextPhase)
        remainingMillis = nextDurationSeconds * MILLIS_PER_SECOND
        val shouldKeepRunning = wasRunning && settings.autoStartNextSession

        if (shouldKeepRunning) {
            phaseEndElapsedMs = timeProvider.elapsedRealtimeMs() + remainingMillis
            _uiState.value = current.copy(
                phase = nextPhase,
                remainingSeconds = nextDurationSeconds,
                totalDurationSeconds = nextDurationSeconds,
                status = TimerStatus.Running,
                completedWorkSessionsInCycle = nextCompletedInCycle
            )
            serviceController.startForegroundTimer()
            launchCountdownLoop()
        } else {
            _uiState.value = current.copy(
                phase = nextPhase,
                remainingSeconds = nextDurationSeconds,
                totalDurationSeconds = nextDurationSeconds,
                status = TimerStatus.Idle,
                completedWorkSessionsInCycle = nextCompletedInCycle
            )
            serviceController.stopForegroundTimer()
        }
    }

    fun updateSettings(newSettings: TimerSettings) {
        val sanitized = newSettings.sanitized()
        settingsRepository.saveSettings(sanitized)

        val current = _uiState.value
        if (current.status == TimerStatus.Idle) {
            val updatedDurationSeconds = sanitized.durationSecondsFor(current.phase)
            remainingMillis = updatedDurationSeconds * MILLIS_PER_SECOND
            _uiState.value = current.copy(
                remainingSeconds = updatedDurationSeconds,
                totalDurationSeconds = updatedDurationSeconds,
                settings = sanitized
            )
        } else {
            _uiState.value = current.copy(settings = sanitized)
        }
    }

    fun updateWorkDuration(minutes: Int) {
        updateSettings(_uiState.value.settings.copy(workDurationMinutes = minutes))
    }

    fun updateShortBreakDuration(minutes: Int) {
        updateSettings(_uiState.value.settings.copy(shortBreakDurationMinutes = minutes))
    }

    fun updateLongBreakDuration(minutes: Int) {
        updateSettings(_uiState.value.settings.copy(longBreakDurationMinutes = minutes))
    }

    fun updateAutoStartNextSession(enabled: Boolean) {
        updateSettings(_uiState.value.settings.copy(autoStartNextSession = enabled))
    }

    fun restoreDefaultSettings() {
        updateSettings(TimerSettings())
    }

    private fun launchCountdownLoop() {
        countdownJob?.cancel()
        countdownJob = scope.launch {
            while (isActive) {
                val current = _uiState.value
                if (current.status != TimerStatus.Running) break

                val now = timeProvider.elapsedRealtimeMs()
                val remainingMs = (phaseEndElapsedMs - now).coerceAtLeast(0L)

                if (remainingMs == 0L) {
                    handlePhaseCompletion(current)
                    if (_uiState.value.status != TimerStatus.Running) break
                    continue
                }

                val nextDelayMs = computeNextDelayMs(remainingMs)
                delay(nextDelayMs)

                val latest = _uiState.value
                if (latest.status != TimerStatus.Running) break

                val updatedRemainingMs = (phaseEndElapsedMs - timeProvider.elapsedRealtimeMs())
                    .coerceAtLeast(0L)
                remainingMillis = updatedRemainingMs

                if (updatedRemainingMs > 0L) {
                    val updatedSeconds = millisToCeilSeconds(updatedRemainingMs)
                    if (updatedSeconds != latest.remainingSeconds) {
                        _uiState.value = latest.copy(remainingSeconds = updatedSeconds)
                    }
                } else {
                    handlePhaseCompletion(latest)
                    if (_uiState.value.status != TimerStatus.Running) break
                }
            }
        }
    }

    private fun handlePhaseCompletion(completedState: PomodoroUiState) {
        val settings = completedState.settings
        val completedPhase = completedState.phase

        val (nextPhase, nextCompletedInCycle) = when (completedPhase) {
            TimerPhase.Work -> {
                val incremented = completedState.completedWorkSessionsInCycle + 1
                if (incremented >= completedState.sessionsPerCycle) {
                    TimerPhase.LongBreak to completedState.sessionsPerCycle
                } else {
                    TimerPhase.ShortBreak to incremented
                }
            }
            TimerPhase.ShortBreak -> {
                TimerPhase.Work to completedState.completedWorkSessionsInCycle
            }
            TimerPhase.LongBreak -> {
                TimerPhase.Work to 0
            }
        }

        val nextDurationSeconds = settings.durationSecondsFor(nextPhase)
        val nextDurationMinutes = nextDurationSeconds / TimerSettings.SECONDS_PER_MINUTE
        val autoStart = settings.autoStartNextSession

        remainingMillis = nextDurationSeconds * MILLIS_PER_SECOND

        timerNotifier.showSessionCompleteNotification(
            SessionCompletionEvent(
                completedPhase = completedPhase,
                nextPhase = nextPhase,
                nextDurationMinutes = nextDurationMinutes,
                autoStarted = autoStart
            )
        )

        if (autoStart) {
            phaseEndElapsedMs = timeProvider.elapsedRealtimeMs() + remainingMillis
            _uiState.value = completedState.copy(
                phase = nextPhase,
                remainingSeconds = nextDurationSeconds,
                totalDurationSeconds = nextDurationSeconds,
                status = TimerStatus.Running,
                completedWorkSessionsInCycle = nextCompletedInCycle
            )
        } else {
            countdownJob?.cancel()
            countdownJob = null
            _uiState.value = completedState.copy(
                phase = nextPhase,
                remainingSeconds = nextDurationSeconds,
                totalDurationSeconds = nextDurationSeconds,
                status = TimerStatus.Idle,
                completedWorkSessionsInCycle = nextCompletedInCycle
            )
            serviceController.stopForegroundTimer()
        }
    }

    private fun computeNextDelayMs(remainingMs: Long): Long {
        val remainder = remainingMs % tickIntervalMs
        val boundaryDelay = if (remainder == 0L) tickIntervalMs else remainder
        return boundaryDelay.coerceAtLeast(1L)
    }

    private fun millisToCeilSeconds(millis: Long): Int {
        if (millis <= 0L) return 0
        return ((millis + MILLIS_PER_SECOND - 1L) / MILLIS_PER_SECOND).toInt()
    }

    companion object {
        private const val DEFAULT_TICK_INTERVAL_MS = 1_000L
        private const val MILLIS_PER_SECOND = 1_000L
    }
}
