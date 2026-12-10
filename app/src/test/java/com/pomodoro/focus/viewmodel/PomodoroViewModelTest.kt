package com.pomodoro.focus.viewmodel

import com.pomodoro.focus.data.TaskTrackingRepository
import com.pomodoro.focus.model.PomodoroTask
import com.pomodoro.focus.model.TaskCategory
import com.pomodoro.focus.model.TaskTrackingSnapshot
import com.pomodoro.focus.model.TimerPhase
import com.pomodoro.focus.model.TimerStatus
import com.pomodoro.focus.model.formatMinutesSummary
import com.pomodoro.focus.model.formatTimerSeconds
import com.pomodoro.focus.notification.TimerNotifier
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PomodoroViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeNotifier: FakeTimerNotifier
    private lateinit var fakeTaskRepository: FakeTaskTrackingRepository
    private lateinit var viewModel: PomodoroViewModel
    private var nextId = 1

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeNotifier = FakeTimerNotifier()
        fakeTaskRepository = FakeTaskTrackingRepository()
        nextId = 1
        viewModel = PomodoroViewModel(
            timerNotifier = fakeNotifier,
            taskRepository = fakeTaskRepository,
            idGenerator = { "id-${nextId++}" },
            epochClockMs = { 1_700_000_000_000L }
        )
    }

    @After
    fun tearDown() {
        viewModel.reset()
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_isWorkIdleAt25MinutesWithNoActiveTask() {
        val state = viewModel.uiState.value

        assertEquals(TimerPhase.Work, state.phase)
        assertEquals(1_500, state.remainingSeconds)
        assertEquals(TimerStatus.Idle, state.status)
        assertEquals(1f, state.progress, 0.0001f)
        assertFalse(state.isResetAvailable)
        assertNull(state.activeTask)
        assertTrue(state.taskTracking.tasks.isEmpty())
    }

    @Test
    fun start_ticksDownEverySecond() = runTest(testDispatcher) {
        viewModel.onPrimaryAction()
        runCurrent()

        assertEquals(TimerStatus.Running, viewModel.uiState.value.status)

        advanceTimeBy(3_000L)
        runCurrent()

        assertEquals(1_497, viewModel.uiState.value.remainingSeconds)
        assertTrue(viewModel.uiState.value.isResetAvailable)

        viewModel.pause()
    }

    @Test
    fun pauseAndResume_preservesRemainingTimeAndContinues() = runTest(testDispatcher) {
        viewModel.startOrResume()
        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(1_495, viewModel.uiState.value.remainingSeconds)

        viewModel.onPrimaryAction()
        assertEquals(TimerStatus.Paused, viewModel.uiState.value.status)

        advanceTimeBy(10_000L)
        runCurrent()
        assertEquals(1_495, viewModel.uiState.value.remainingSeconds)

        viewModel.onPrimaryAction()
        assertEquals(TimerStatus.Running, viewModel.uiState.value.status)
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(1_493, viewModel.uiState.value.remainingSeconds)

        viewModel.pause()
    }

    @Test
    fun reset_cancelsCountdownAndRestoresPhaseDuration() = runTest(testDispatcher) {
        viewModel.startOrResume()
        advanceTimeBy(12_000L)
        runCurrent()
        assertEquals(1_488, viewModel.uiState.value.remainingSeconds)

        viewModel.reset()
        advanceTimeBy(5_000L)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(TimerPhase.Work, state.phase)
        assertEquals(1_500, state.remainingSeconds)
        assertEquals(TimerStatus.Idle, state.status)
    }

    @Test
    fun workCompletion_switchesToBreakAutomaticallyAndTriggersNotification() = runTest(testDispatcher) {
        viewModel.startOrResume()
        advanceTimeBy(1_500_000L)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(TimerPhase.Break, state.phase)
        assertEquals(300, state.remainingSeconds)
        assertEquals(TimerStatus.Running, state.status)
        assertEquals(listOf(TimerPhase.Work), fakeNotifier.completedPhases)

        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(298, viewModel.uiState.value.remainingSeconds)

        viewModel.pause()
    }

    @Test
    fun breakCompletion_switchesBackToWorkAutomaticallyAndTriggersNotification() = runTest(testDispatcher) {
        viewModel.startOrResume()
        advanceTimeBy(1_800_000L)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(TimerPhase.Work, state.phase)
        assertEquals(1_500, state.remainingSeconds)
        assertEquals(TimerStatus.Running, state.status)
        assertEquals(listOf(TimerPhase.Work, TimerPhase.Break), fakeNotifier.completedPhases)

        viewModel.pause()
    }

    @Test
    fun addTask_selectsNewTaskClampsEstimateAndPersists() {
        viewModel.addTask(
            title = "  Write sprint report  ",
            category = TaskCategory.Work,
            estimatedPomodoros = 20
        )

        val activeTask = viewModel.uiState.value.activeTask
        assertNotNull(activeTask)
        assertEquals("Write sprint report", activeTask!!.title)
        assertEquals(TaskCategory.Work, activeTask.category)
        assertEquals(PomodoroTask.MAX_ESTIMATED_POMODOROS, activeTask.estimatedPomodoros)
        assertEquals(0, activeTask.completedPomodoros)
        assertEquals(1, fakeTaskRepository.savedSnapshot.tasks.size)

        // Blank title is ignored
        viewModel.addTask(title = "   ", category = TaskCategory.Study, estimatedPomodoros = 2)
        assertEquals(1, viewModel.uiState.value.taskTracking.tasks.size)
    }

    @Test
    fun workCompletion_ticksOffPomodoroCirclesAndMarksTaskDoneWhenEstimateReached() = runTest(testDispatcher) {
        viewModel.addTask(
            title = "Read Design Patterns",
            category = TaskCategory.Reading,
            estimatedPomodoros = 2
        )

        viewModel.startOrResume()
        // Complete first 25-minute Work session
        advanceTimeBy(1_500_000L)
        runCurrent()

        val afterFirst = viewModel.uiState.value.activeTask!!
        assertEquals(1, afterFirst.completedPomodoros)
        assertFalse(afterFirst.isGoalReached)
        assertFalse(afterFirst.isCompleted)
        assertEquals(listOf("Read Design Patterns"), fakeNotifier.notifiedTaskTitles)

        // Complete 5-minute Break + second 25-minute Work session
        advanceTimeBy(1_800_000L)
        runCurrent()

        val afterSecond = viewModel.uiState.value.activeTask!!
        assertEquals(2, afterSecond.completedPomodoros)
        assertTrue(afterSecond.isGoalReached)
        assertTrue(afterSecond.isCompleted)
        assertEquals(2, viewModel.uiState.value.taskTracking.totalCompletedSessions)
        assertEquals(50, viewModel.uiState.value.taskTracking.totalFocusedMinutes)

        viewModel.pause()
    }

    @Test
    fun categorySummaries_groupCompletedSessionsByTagAndSortByMinutes() = runTest(testDispatcher) {
        // Complete 2 Study sessions (50m)
        viewModel.addTask(title = "Algorithms chapter", category = TaskCategory.Study, estimatedPomodoros = 3)
        viewModel.startOrResume()
        advanceTimeBy(1_500_000L) // Work 1 (Study)
        advanceTimeBy(1_800_000L) // Break + Work 2 (Study)
        runCurrent()
        viewModel.reset() // Back to Break idle
        viewModel.reset() // Back to Work idle

        // Complete 1 Reading session (25m)
        viewModel.addTask(title = "Clean Code", category = TaskCategory.Reading, estimatedPomodoros = 2)
        viewModel.startOrResume()
        advanceTimeBy(1_500_000L) // Work 3 (Reading)
        runCurrent()
        viewModel.pause()

        val tracking = viewModel.uiState.value.taskTracking
        assertEquals(3, tracking.totalCompletedSessions)
        assertEquals(75, tracking.totalFocusedMinutes)

        val summaries = tracking.categorySummaries
        assertEquals(2, summaries.size)
        assertEquals(TaskCategory.Study, summaries[0].category)
        assertEquals(2, summaries[0].completedSessions)
        assertEquals(50, summaries[0].totalMinutes)
        assertEquals(50f / 75f, summaries[0].shareFraction, 0.001f)

        assertEquals(TaskCategory.Reading, summaries[1].category)
        assertEquals(1, summaries[1].completedSessions)
        assertEquals(25, summaries[1].totalMinutes)
        assertEquals(25f / 75f, summaries[1].shareFraction, 0.001f)
    }

    @Test
    fun categoryFilterAndTaskManagement_filterToggleUpdateAndDeleteWorkCleanly() {
        viewModel.addTask(title = "Study math", category = TaskCategory.Study, estimatedPomodoros = 3)
        viewModel.addTask(title = "Ship feature", category = TaskCategory.Work, estimatedPomodoros = 2)

        val workTaskId = viewModel.uiState.value.activeTask!!.id
        val studyTaskId = viewModel.uiState.value.taskTracking.tasks.first { it.category == TaskCategory.Study }.id

        // Filter by Study
        viewModel.setCategoryFilter(TaskCategory.Study)
        assertEquals(1, viewModel.uiState.value.taskTracking.filteredTasks.size)
        assertEquals(studyTaskId, viewModel.uiState.value.taskTracking.filteredTasks.first().id)

        // Clear filter
        viewModel.setCategoryFilter(null)
        assertEquals(2, viewModel.uiState.value.taskTracking.filteredTasks.size)

        // Update estimate on Work task
        viewModel.updateTaskEstimate(workTaskId, 5)
        assertEquals(5, viewModel.uiState.value.activeTask!!.estimatedPomodoros)

        // Mark active Work task completed -> active shifts to remaining incomplete Study task
        viewModel.toggleTaskCompleted(workTaskId)
        assertEquals(studyTaskId, viewModel.uiState.value.activeTask!!.id)

        // Delete Study task -> no incomplete tasks left, active becomes null
        viewModel.deleteTask(studyTaskId)
        assertNull(viewModel.uiState.value.activeTask)
        assertEquals(1, viewModel.uiState.value.taskTracking.tasks.size)
    }

    @Test
    fun doubleStart_doesNotDoubleTick() = runTest(testDispatcher) {
        viewModel.startOrResume()
        viewModel.startOrResume()

        advanceTimeBy(4_000L)
        runCurrent()

        assertEquals(1_496, viewModel.uiState.value.remainingSeconds)
        viewModel.pause()
    }

    @Test
    fun resetWhenIdleAtBreakStart_returnsToWorkPhase() = runTest(testDispatcher) {
        viewModel.startOrResume()
        advanceTimeBy(1_500_000L)
        runCurrent()
        assertEquals(TimerPhase.Break, viewModel.uiState.value.phase)

        viewModel.reset()
        assertEquals(TimerPhase.Break, viewModel.uiState.value.phase)
        assertEquals(300, viewModel.uiState.value.remainingSeconds)
        assertEquals(TimerStatus.Idle, viewModel.uiState.value.status)

        viewModel.reset()
        assertEquals(TimerPhase.Work, viewModel.uiState.value.phase)
        assertEquals(1_500, viewModel.uiState.value.remainingSeconds)
        assertEquals(TimerStatus.Idle, viewModel.uiState.value.status)
    }

    @Test
    fun formatHelpers_formatSecondsAndMinutesCorrectly() {
        assertEquals("25:00", formatTimerSeconds(1_500, Locale.US))
        assertEquals("05:00", formatTimerSeconds(300, Locale.US))
        assertEquals("00:09", formatTimerSeconds(9, Locale.US))
        assertEquals("00:00", formatTimerSeconds(0, Locale.US))
        assertEquals("00:00", formatTimerSeconds(-5, Locale.US))

        assertEquals("25m", formatMinutesSummary(25))
        assertEquals("1h", formatMinutesSummary(60))
        assertEquals("1h 15m", formatMinutesSummary(75))
        assertEquals("0m", formatMinutesSummary(-10))
    }

    private class FakeTimerNotifier : TimerNotifier {
        val completedPhases = mutableListOf<TimerPhase>()
        val notifiedTaskTitles = mutableListOf<String?>()

        override fun createNotificationChannel() = Unit

        override fun showSessionCompleteNotification(
            completedPhase: TimerPhase,
            activeTaskTitle: String?
        ) {
            completedPhases += completedPhase
            notifiedTaskTitles += activeTaskTitle
        }
    }

    private class FakeTaskTrackingRepository : TaskTrackingRepository {
        var savedSnapshot: TaskTrackingSnapshot = TaskTrackingSnapshot()

        override fun loadSnapshot(): TaskTrackingSnapshot = savedSnapshot

        override fun saveSnapshot(snapshot: TaskTrackingSnapshot) {
            savedSnapshot = snapshot
        }
    }
}
