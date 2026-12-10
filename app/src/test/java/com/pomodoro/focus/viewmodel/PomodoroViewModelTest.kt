package com.pomodoro.focus.viewmodel

import android.app.Notification
import com.pomodoro.focus.data.TimerSettingsRepository
import com.pomodoro.focus.engine.ElapsedTimeProvider
import com.pomodoro.focus.engine.PomodoroTimerEngine
import com.pomodoro.focus.engine.TimerServiceController
import com.pomodoro.focus.model.PomodoroUiState
import com.pomodoro.focus.model.TimerPhase
import com.pomodoro.focus.model.TimerSettings
import com.pomodoro.focus.model.TimerStatus
import com.pomodoro.focus.model.formatTimerSeconds
import com.pomodoro.focus.notification.SessionCompletionEvent
import com.pomodoro.focus.notification.TimerNotifier
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PomodoroViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var engineScope: CoroutineScope
    private lateinit var fakeNotifier: FakeTimerNotifier
    private lateinit var fakeSettingsRepo: FakeTimerSettingsRepository
    private lateinit var fakeServiceController: FakeTimerServiceController
    private var virtualElapsedTimeMs: Long = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        engineScope = CoroutineScope(SupervisorJob() + testDispatcher)
        fakeNotifier = FakeTimerNotifier()
        fakeSettingsRepo = FakeTimerSettingsRepository()
        fakeServiceController = FakeTimerServiceController()
        virtualElapsedTimeMs = 0L
    }

    @After
    fun tearDown() {
        engineScope.cancel()
        Dispatchers.resetMain()
    }

    private fun TestScope.createViewModel(
        initialSettings: TimerSettings = TimerSettings()
    ): PomodoroViewModel {
        fakeSettingsRepo.savedSettings = initialSettings
        val engine = PomodoroTimerEngine(
            scope = engineScope,
            timerNotifier = fakeNotifier,
            settingsRepository = fakeSettingsRepo,
            timeProvider = ElapsedTimeProvider { testScheduler.currentTime + virtualElapsedTimeMs },
            serviceController = fakeServiceController
        )
        return PomodoroViewModel(timerEngine = engine)
    }

    @Test
    fun initialState_isWorkIdleAt25Minutes() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        val state = viewModel.uiState.value

        assertEquals(TimerPhase.Work, state.phase)
        assertEquals(1_500, state.remainingSeconds)
        assertEquals(1_500, state.totalDurationSeconds)
        assertEquals(TimerStatus.Idle, state.status)
        assertEquals(0, state.completedWorkSessionsInCycle)
        assertEquals(1, state.currentWorkSessionNumber)
        assertEquals(1f, state.progress, 0.0001f)
        assertFalse(state.isResetAvailable)
    }

    @Test
    fun start_ticksDownEverySecondAndStartsForegroundService() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.onPrimaryAction()
        runCurrent()

        assertEquals(TimerStatus.Running, viewModel.uiState.value.status)
        assertTrue(fakeServiceController.isRunning)
        assertEquals(1, fakeServiceController.startCalls)

        advanceTimeBy(3_000L)
        runCurrent()

        assertEquals(1_497, viewModel.uiState.value.remainingSeconds)
        assertTrue(viewModel.uiState.value.isResetAvailable)

        viewModel.pause()
    }

    @Test
    fun pauseAndResume_preservesRemainingTimeAndKeepsForegroundServiceAlive() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.startOrResume()
        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(1_495, viewModel.uiState.value.remainingSeconds)

        // Pause keeps foreground service active so notification Resume/Skip actions stay available
        viewModel.onPrimaryAction()
        assertEquals(TimerStatus.Paused, viewModel.uiState.value.status)
        assertTrue(fakeServiceController.isRunning)

        // Advance time while paused: countdown must not change
        advanceTimeBy(10_000L)
        runCurrent()
        assertEquals(1_495, viewModel.uiState.value.remainingSeconds)

        // Resume
        viewModel.onPrimaryAction()
        assertEquals(TimerStatus.Running, viewModel.uiState.value.status)
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(1_493, viewModel.uiState.value.remainingSeconds)

        viewModel.pause()
    }

    @Test
    fun reset_cancelsCountdownStopsServiceAndRestoresPhaseDuration() = runTest(testDispatcher) {
        val viewModel = createViewModel()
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
        assertFalse(fakeServiceController.isRunning)
    }

    @Test
    fun workCompletion_switchesToShortBreakAutomaticallyAndTriggersNotification() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.startOrResume()
        advanceTimeBy(1_500_000L)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(TimerPhase.ShortBreak, state.phase)
        assertEquals(300, state.remainingSeconds)
        assertEquals(TimerStatus.Running, state.status)
        assertEquals(1, state.completedWorkSessionsInCycle)
        assertEquals(1, fakeNotifier.completionEvents.size)
        assertEquals(
            SessionCompletionEvent(
                completedPhase = TimerPhase.Work,
                nextPhase = TimerPhase.ShortBreak,
                nextDurationMinutes = 5,
                autoStarted = true
            ),
            fakeNotifier.completionEvents.first()
        )

        // Verify ShortBreak immediately continues counting down
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(298, viewModel.uiState.value.remainingSeconds)

        viewModel.pause()
    }

    @Test
    fun fourCompletedWorkSessions_automaticallyTriggersLongBreakThenResetsCycle() = runTest(testDispatcher) {
        val customSettings = TimerSettings(
            workDurationMinutes = 2,
            shortBreakDurationMinutes = 1,
            longBreakDurationMinutes = 20,
            autoStartNextSession = true
        )
        val viewModel = createViewModel(initialSettings = customSettings)
        viewModel.startOrResume()

        // Complete 3 Work sessions (2m each) + 3 Short Breaks (1m each) = 9 minutes
        advanceTimeBy(9 * 60_000L)
        runCurrent()

        val beforeFourthWork = viewModel.uiState.value
        assertEquals(TimerPhase.Work, beforeFourthWork.phase)
        assertEquals(3, beforeFourthWork.completedWorkSessionsInCycle)
        assertEquals(4, beforeFourthWork.currentWorkSessionNumber)

        // Complete 4th Work session (2m) -> should trigger 20-minute LongBreak!
        advanceTimeBy(2 * 60_000L)
        runCurrent()

        val longBreakState = viewModel.uiState.value
        assertEquals(TimerPhase.LongBreak, longBreakState.phase)
        assertEquals(20 * 60, longBreakState.remainingSeconds)
        assertEquals(20 * 60, longBreakState.totalDurationSeconds)
        assertEquals(TimerStatus.Running, longBreakState.status)
        assertEquals(4, longBreakState.completedWorkSessionsInCycle)
        assertEquals(
            SessionCompletionEvent(
                completedPhase = TimerPhase.Work,
                nextPhase = TimerPhase.LongBreak,
                nextDurationMinutes = 20,
                autoStarted = true
            ),
            fakeNotifier.completionEvents.last()
        )

        // Complete 20-minute LongBreak -> returns to Work session 1 of new cycle
        advanceTimeBy(20 * 60_000L)
        runCurrent()

        val newCycleState = viewModel.uiState.value
        assertEquals(TimerPhase.Work, newCycleState.phase)
        assertEquals(2 * 60, newCycleState.remainingSeconds)
        assertEquals(0, newCycleState.completedWorkSessionsInCycle)
        assertEquals(1, newCycleState.currentWorkSessionNumber)
        assertEquals(TimerStatus.Running, newCycleState.status)

        viewModel.pause()
    }

    @Test
    fun autoStartDisabled_waitsForManualTapAfterPhaseCompletion() = runTest(testDispatcher) {
        val settings = TimerSettings(
            workDurationMinutes = 1,
            shortBreakDurationMinutes = 1,
            longBreakDurationMinutes = 15,
            autoStartNextSession = false
        )
        val viewModel = createViewModel(initialSettings = settings)
        viewModel.startOrResume()

        // Complete 1-minute Work session
        advanceTimeBy(60_000L)
        runCurrent()

        val waitingState = viewModel.uiState.value
        assertEquals(TimerPhase.ShortBreak, waitingState.phase)
        assertEquals(60, waitingState.remainingSeconds)
        assertEquals(TimerStatus.Idle, waitingState.status)
        assertEquals(1, waitingState.completedWorkSessionsInCycle)
        assertFalse(fakeServiceController.isRunning)
        assertEquals(false, fakeNotifier.completionEvents.last().autoStarted)

        // Advance time: timer must stay idle until manual tap
        advanceTimeBy(10_000L)
        runCurrent()
        assertEquals(60, viewModel.uiState.value.remainingSeconds)
        assertEquals(TimerStatus.Idle, viewModel.uiState.value.status)

        // Manual start begins the ShortBreak
        viewModel.onPrimaryAction()
        advanceTimeBy(3_000L)
        runCurrent()
        assertEquals(TimerStatus.Running, viewModel.uiState.value.status)
        assertEquals(57, viewModel.uiState.value.remainingSeconds)
        assertTrue(fakeServiceController.isRunning)

        viewModel.pause()
    }

    @Test
    fun customDurations_applyImmediatelyWhenIdleAndPersistToRepository() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.updateWorkDuration(45)
        viewModel.updateShortBreakDuration(10)
        viewModel.updateLongBreakDuration(25)
        viewModel.updateAutoStartNextSession(false)

        val state = viewModel.uiState.value
        assertEquals(45 * 60, state.remainingSeconds)
        assertEquals(45 * 60, state.totalDurationSeconds)
        assertEquals(45, state.settings.workDurationMinutes)
        assertEquals(10, state.settings.shortBreakDurationMinutes)
        assertEquals(25, state.settings.longBreakDurationMinutes)
        assertFalse(state.settings.autoStartNextSession)
        assertEquals(state.settings, fakeSettingsRepo.savedSettings)
    }

    @Test
    fun customDurations_clampOutOfRangeLongBreakTo15To30Minutes() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.updateLongBreakDuration(5)
        assertEquals(15, viewModel.uiState.value.settings.longBreakDurationMinutes)

        viewModel.updateLongBreakDuration(60)
        assertEquals(30, viewModel.uiState.value.settings.longBreakDurationMinutes)
    }

    @Test
    fun customDurations_doNotInterruptActiveCountdown() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.startOrResume()
        advanceTimeBy(10_000L)
        runCurrent()
        assertEquals(1_490, viewModel.uiState.value.remainingSeconds)

        viewModel.updateWorkDuration(50)

        // Active countdown stays intact at 1_490 / 1_500
        assertEquals(1_490, viewModel.uiState.value.remainingSeconds)
        assertEquals(1_500, viewModel.uiState.value.totalDurationSeconds)
        assertEquals(50, viewModel.uiState.value.settings.workDurationMinutes)

        // Resetting applies the new 50-minute work duration
        viewModel.reset()
        assertEquals(3_000, viewModel.uiState.value.remainingSeconds)
        assertEquals(3_000, viewModel.uiState.value.totalDurationSeconds)
    }

    @Test
    fun skip_movesToNextPhaseWithoutCountingIncompleteWorkSession() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.startOrResume()
        advanceTimeBy(5_000L)
        runCurrent()

        // Skip Work while Running with autoStart ON -> moves to ShortBreak Running, 0 completed
        viewModel.skip()
        val breakState = viewModel.uiState.value
        assertEquals(TimerPhase.ShortBreak, breakState.phase)
        assertEquals(300, breakState.remainingSeconds)
        assertEquals(TimerStatus.Running, breakState.status)
        assertEquals(0, breakState.completedWorkSessionsInCycle)
        assertTrue(fakeNotifier.completionEvents.isEmpty())

        // Turn auto-start OFF and skip ShortBreak -> moves to Work Idle & stops service
        viewModel.updateAutoStartNextSession(false)
        viewModel.skip()
        val workState = viewModel.uiState.value
        assertEquals(TimerPhase.Work, workState.phase)
        assertEquals(1_500, workState.remainingSeconds)
        assertEquals(TimerStatus.Idle, workState.status)
        assertFalse(fakeServiceController.isRunning)
    }

    @Test
    fun doubleStart_doesNotDoubleTick() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.startOrResume()
        viewModel.startOrResume()

        advanceTimeBy(4_000L)
        runCurrent()

        assertEquals(1_496, viewModel.uiState.value.remainingSeconds)
        viewModel.pause()
    }

    @Test
    fun clockJump_keepsCountdownAccurateWithZeroDrift() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.startOrResume()
        runCurrent()

        // Simulate OS waking up 9 seconds later on monotonic clock after a single 1s coroutine tick
        virtualElapsedTimeMs = 9_000L
        advanceTimeBy(1_000L)
        runCurrent()

        // Total elapsed = 1s scheduler + 9s clock jump = 10s
        assertEquals(1_490, viewModel.uiState.value.remainingSeconds)
        viewModel.pause()
    }

    @Test
    fun resetWhenIdleAtBreakStart_returnsToWorkPhase() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.startOrResume()
        advanceTimeBy(1_500_000L)
        runCurrent()
        assertEquals(TimerPhase.ShortBreak, viewModel.uiState.value.phase)

        // First reset stops ShortBreak at 05:00 Idle
        viewModel.reset()
        assertEquals(TimerPhase.ShortBreak, viewModel.uiState.value.phase)
        assertEquals(300, viewModel.uiState.value.remainingSeconds)
        assertEquals(TimerStatus.Idle, viewModel.uiState.value.status)

        // Second reset returns to Work 25:00 Idle
        viewModel.reset()
        assertEquals(TimerPhase.Work, viewModel.uiState.value.phase)
        assertEquals(1_500, viewModel.uiState.value.remainingSeconds)
        assertEquals(TimerStatus.Idle, viewModel.uiState.value.status)
    }

    @Test
    fun formatTimerSeconds_formatsMinutesAndSecondsCorrectly() {
        assertEquals("90:00", formatTimerSeconds(5_400, Locale.US))
        assertEquals("25:00", formatTimerSeconds(1_500, Locale.US))
        assertEquals("15:00", formatTimerSeconds(900, Locale.US))
        assertEquals("05:00", formatTimerSeconds(300, Locale.US))
        assertEquals("00:09", formatTimerSeconds(9, Locale.US))
        assertEquals("00:00", formatTimerSeconds(0, Locale.US))
        assertEquals("00:00", formatTimerSeconds(-5, Locale.US))
    }

    private class FakeTimerNotifier : TimerNotifier {
        val completionEvents = mutableListOf<SessionCompletionEvent>()
        var cancelCompletionCalls = 0

        override fun createNotificationChannels() = Unit

        override fun showSessionCompleteNotification(event: SessionCompletionEvent) {
            completionEvents += event
        }

        override fun cancelCompletionNotification() {
            cancelCompletionCalls += 1
        }

        override fun buildOngoingNotification(state: PomodoroUiState): Notification {
            throw UnsupportedOperationException("Not used in JVM unit tests")
        }

        override fun updateOngoingNotification(state: PomodoroUiState) = Unit
    }

    private class FakeTimerSettingsRepository : TimerSettingsRepository {
        var savedSettings: TimerSettings = TimerSettings()

        override fun loadSettings(): TimerSettings = savedSettings

        override fun saveSettings(settings: TimerSettings) {
            savedSettings = settings
        }
    }

    private class FakeTimerServiceController : TimerServiceController {
        var isRunning: Boolean = false
        var startCalls: Int = 0
        var stopCalls: Int = 0

        override fun startForegroundTimer() {
            isRunning = true
            startCalls += 1
        }

        override fun stopForegroundTimer() {
            isRunning = false
            stopCalls += 1
        }
    }
}
