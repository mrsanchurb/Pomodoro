package com.pomodoro.focus.viewmodel

import com.pomodoro.focus.model.TimerPhase
import com.pomodoro.focus.model.TimerStatus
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PomodoroViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeNotifier: FakeTimerNotifier
    private lateinit var viewModel: PomodoroViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeNotifier = FakeTimerNotifier()
        viewModel = PomodoroViewModel(timerNotifier = fakeNotifier)
    }

    @After
    fun tearDown() {
        viewModel.reset()
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_isWorkIdleAt25Minutes() {
        val state = viewModel.uiState.value

        assertEquals(TimerPhase.Work, state.phase)
        assertEquals(1_500, state.remainingSeconds)
        assertEquals(TimerStatus.Idle, state.status)
        assertEquals(1f, state.progress, 0.0001f)
        assertFalse(state.isResetAvailable)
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

        // Pause
        viewModel.onPrimaryAction()
        assertEquals(TimerStatus.Paused, viewModel.uiState.value.status)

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

        // Verify Break immediately continues counting down
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(298, viewModel.uiState.value.remainingSeconds)

        viewModel.pause()
    }

    @Test
    fun breakCompletion_switchesBackToWorkAutomaticallyAndTriggersNotification() = runTest(testDispatcher) {
        viewModel.startOrResume()
        // Complete 25-minute Work + 5-minute Break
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

        // First reset stops Break at 05:00 Idle
        viewModel.reset()
        assertEquals(TimerPhase.Break, viewModel.uiState.value.phase)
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
        assertEquals("25:00", formatTimerSeconds(1_500, Locale.US))
        assertEquals("05:00", formatTimerSeconds(300, Locale.US))
        assertEquals("00:09", formatTimerSeconds(9, Locale.US))
        assertEquals("00:00", formatTimerSeconds(0, Locale.US))
        assertEquals("00:00", formatTimerSeconds(-5, Locale.US))
    }

    private class FakeTimerNotifier : TimerNotifier {
        val completedPhases = mutableListOf<TimerPhase>()

        override fun createNotificationChannel() = Unit

        override fun showSessionCompleteNotification(completedPhase: TimerPhase) {
            completedPhases += completedPhase
        }
    }
}
