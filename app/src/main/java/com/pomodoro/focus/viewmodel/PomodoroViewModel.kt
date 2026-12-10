package com.pomodoro.focus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pomodoro.focus.data.TaskTrackingRepository
import com.pomodoro.focus.model.CompletedSessionRecord
import com.pomodoro.focus.model.PomodoroTask
import com.pomodoro.focus.model.PomodoroUiState
import com.pomodoro.focus.model.TaskCategory
import com.pomodoro.focus.model.TaskTrackingSnapshot
import com.pomodoro.focus.model.TimerPhase
import com.pomodoro.focus.model.TimerStatus
import com.pomodoro.focus.notification.TimerNotifier
import java.util.UUID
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
    private val taskRepository: TaskTrackingRepository,
    private val tickIntervalMs: Long = DEFAULT_TICK_INTERVAL_MS,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val epochClockMs: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PomodoroUiState(
            taskTracking = taskRepository.loadSnapshot()
        )
    )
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
                    val activeTask = current.activeTask
                    val updatedTracking = if (completedPhase == TimerPhase.Work) {
                        recordCompletedWorkSession(current.taskTracking)
                    } else {
                        current.taskTracking
                    }

                    timerNotifier.showSessionCompleteNotification(
                        completedPhase = completedPhase,
                        activeTaskTitle = activeTask?.title
                    )
                    _uiState.value = current.copy(
                        phase = nextPhase,
                        remainingSeconds = nextPhase.durationSeconds,
                        status = TimerStatus.Running,
                        taskTracking = updatedTracking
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

            state.copy(
                phase = targetPhase,
                remainingSeconds = targetPhase.durationSeconds,
                status = TimerStatus.Idle
            )
        }
    }

    fun addTask(
        title: String,
        category: TaskCategory,
        estimatedPomodoros: Int
    ) {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return

        val clampedEstimate = estimatedPomodoros.coerceIn(
            PomodoroTask.MIN_ESTIMATED_POMODOROS,
            PomodoroTask.MAX_ESTIMATED_POMODOROS
        )
        val newTask = PomodoroTask(
            id = idGenerator(),
            title = trimmedTitle,
            category = category,
            estimatedPomodoros = clampedEstimate,
            completedPomodoros = 0,
            isCompleted = false,
            createdAtEpochMs = epochClockMs()
        )

        updateTaskTracking { tracking ->
            tracking.copy(
                tasks = listOf(newTask) + tracking.tasks,
                activeTaskId = newTask.id
            )
        }
    }

    fun selectTask(taskId: String?) {
        updateTaskTracking { tracking ->
            val validId = taskId?.takeIf { id -> tracking.tasks.any { it.id == id } }
            tracking.copy(activeTaskId = validId)
        }
    }

    fun toggleTaskCompleted(taskId: String) {
        updateTaskTracking { tracking ->
            val updatedTasks = tracking.tasks.map { task ->
                if (task.id == taskId) {
                    task.copy(isCompleted = !task.isCompleted)
                } else {
                    task
                }
            }
            val toggledTask = updatedTasks.firstOrNull { it.id == taskId }
            val nextActiveId = if (
                tracking.activeTaskId == taskId &&
                toggledTask?.isCompleted == true
            ) {
                updatedTasks.firstOrNull { !it.isCompleted }?.id
            } else {
                tracking.activeTaskId
            }

            tracking.copy(
                tasks = updatedTasks,
                activeTaskId = nextActiveId
            )
        }
    }

    fun updateTaskEstimate(taskId: String, estimatedPomodoros: Int) {
        val clamped = estimatedPomodoros.coerceIn(
            PomodoroTask.MIN_ESTIMATED_POMODOROS,
            PomodoroTask.MAX_ESTIMATED_POMODOROS
        )
        updateTaskTracking { tracking ->
            val updatedTasks = tracking.tasks.map { task ->
                if (task.id == taskId) {
                    task.copy(
                        estimatedPomodoros = clamped,
                        isCompleted = task.completedPomodoros >= clamped
                    )
                } else {
                    task
                }
            }
            tracking.copy(tasks = updatedTasks)
        }
    }

    fun deleteTask(taskId: String) {
        updateTaskTracking { tracking ->
            val updatedTasks = tracking.tasks.filterNot { it.id == taskId }
            val nextActiveId = if (tracking.activeTaskId == taskId) {
                updatedTasks.firstOrNull { !it.isCompleted }?.id
            } else {
                tracking.activeTaskId
            }
            tracking.copy(
                tasks = updatedTasks,
                activeTaskId = nextActiveId
            )
        }
    }

    fun setCategoryFilter(category: TaskCategory?) {
        _uiState.update { state ->
            state.copy(
                taskTracking = state.taskTracking.copy(selectedCategoryFilter = category)
            )
        }
    }

    private fun recordCompletedWorkSession(tracking: TaskTrackingSnapshot): TaskTrackingSnapshot {
        val activeTask = tracking.activeTask
        val updatedTasks = if (activeTask != null) {
            tracking.tasks.map { task ->
                if (task.id == activeTask.id) {
                    val incremented = task.completedPomodoros + 1
                    task.copy(
                        completedPomodoros = incremented,
                        isCompleted = task.isCompleted || incremented >= task.estimatedPomodoros
                    )
                } else {
                    task
                }
            }
        } else {
            tracking.tasks
        }

        val sessionRecord = CompletedSessionRecord(
            id = idGenerator(),
            taskId = activeTask?.id,
            taskTitle = activeTask?.title,
            category = activeTask?.category ?: TaskCategory.Work,
            durationMinutes = TimerPhase.Work.durationSeconds / SECONDS_PER_MINUTE,
            completedAtEpochMs = epochClockMs()
        )

        val updatedTracking = tracking.copy(
            tasks = updatedTasks,
            sessionHistory = listOf(sessionRecord) + tracking.sessionHistory
        )
        taskRepository.saveSnapshot(updatedTracking)
        return updatedTracking
    }

    private fun updateTaskTracking(
        transform: (TaskTrackingSnapshot) -> TaskTrackingSnapshot
    ) {
        var updatedSnapshot: TaskTrackingSnapshot? = null
        _uiState.update { state ->
            val next = transform(state.taskTracking)
            updatedSnapshot = next
            state.copy(taskTracking = next)
        }
        updatedSnapshot?.let(taskRepository::saveSnapshot)
    }

    override fun onCleared() {
        countdownJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val DEFAULT_TICK_INTERVAL_MS = 1_000L
        private const val SECONDS_PER_MINUTE = 60

        fun factory(
            timerNotifier: TimerNotifier,
            taskRepository: TaskTrackingRepository
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(PomodoroViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return PomodoroViewModel(
                        timerNotifier = timerNotifier,
                        taskRepository = taskRepository
                    ) as T
                }
            }
    }
}
