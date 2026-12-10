package com.pomodoro.focus.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pomodoro.focus.R
import com.pomodoro.focus.model.PomodoroTask
import com.pomodoro.focus.model.PomodoroUiState
import com.pomodoro.focus.model.TaskCategory
import com.pomodoro.focus.model.TaskTrackingSnapshot
import com.pomodoro.focus.model.TimerPhase
import com.pomodoro.focus.model.TimerStatus
import com.pomodoro.focus.ui.components.ActiveTaskFocusCard
import com.pomodoro.focus.ui.components.CircularTimerRing
import com.pomodoro.focus.ui.components.TaskTrackingSheet
import com.pomodoro.focus.ui.theme.CalmBlue
import com.pomodoro.focus.ui.theme.MutedSlate
import com.pomodoro.focus.ui.theme.PomodoroTheme
import com.pomodoro.focus.ui.theme.PureWhite
import com.pomodoro.focus.ui.theme.SoftMist
import com.pomodoro.focus.viewmodel.PomodoroViewModel

@Composable
fun PomodoroRoute(
    viewModel: PomodoroViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var hasRequestedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    var isTaskSheetVisible by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Timer continues smoothly regardless of notification permission grant.
    }

    val handlePrimaryAction = {
        if (
            uiState.status != TimerStatus.Running &&
            !hasRequestedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            val isGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!isGranted) {
                hasRequestedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        viewModel.onPrimaryAction()
    }

    PomodoroScreen(
        uiState = uiState,
        onPrimaryAction = handlePrimaryAction,
        onReset = viewModel::reset,
        onOpenTasks = { isTaskSheetVisible = true },
        onClearActiveTask = { viewModel.selectTask(null) },
        modifier = modifier
    )

    if (isTaskSheetVisible) {
        TaskTrackingSheet(
            tracking = uiState.taskTracking,
            onAddTask = viewModel::addTask,
            onSelectTask = viewModel::selectTask,
            onToggleTaskCompleted = viewModel::toggleTaskCompleted,
            onUpdateTaskEstimate = viewModel::updateTaskEstimate,
            onDeleteTask = viewModel::deleteTask,
            onSelectCategoryFilter = viewModel::setCategoryFilter,
            onDismiss = { isTaskSheetVisible = false }
        )
    }
}

@Composable
fun PomodoroScreen(
    uiState: PomodoroUiState,
    onPrimaryAction: () -> Unit,
    onReset: () -> Unit,
    onOpenTasks: () -> Unit,
    onClearActiveTask: () -> Unit,
    modifier: Modifier = Modifier
) {
    val headerTitle = when (uiState.phase) {
        TimerPhase.Work -> stringResource(R.string.phase_header_work)
        TimerPhase.Break -> stringResource(R.string.phase_header_break)
    }

    val phaseLabel = when (uiState.phase) {
        TimerPhase.Work -> stringResource(R.string.phase_label_focus)
        TimerPhase.Break -> stringResource(R.string.phase_label_break)
    }

    val primaryButtonText = when (uiState.status) {
        TimerStatus.Idle -> stringResource(R.string.action_start)
        TimerStatus.Running -> stringResource(R.string.action_pause)
        TimerStatus.Paused -> stringResource(R.string.action_resume)
    }

    val ringAccessibilityDescription = stringResource(
        R.string.timer_accessibility_description,
        headerTitle,
        uiState.formattedTime
    )

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Top Header: Centered phase indicator + Tasks/Tags trigger
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.size(48.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        PhaseHeaderPill(title = headerTitle)
                    }
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = PureWhite,
                        border = BorderStroke(1.dp, SoftMist)
                    ) {
                        IconButton(
                            onClick = onOpenTasks,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tasks),
                                contentDescription = stringResource(R.string.tasks_open_description),
                                tint = MutedSlate
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Active Task Goal Card with Pomodoro estimate circles & category tag
                ActiveTaskFocusCard(
                    activeTask = uiState.activeTask,
                    onOpenTasks = onOpenTasks,
                    onClearActiveTask = onClearActiveTask
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 2. Center Visual Anchor: Circular progress ring & tabular digits
            CircularTimerRing(
                progress = uiState.progress,
                phaseLabel = phaseLabel,
                formattedTime = uiState.formattedTime,
                accessibilityDescription = ringAccessibilityDescription,
                modifier = Modifier.fillMaxWidth(0.76f)
            )

            Spacer(modifier = Modifier.height(28.dp))

            // 3. Bottom Action Area: Primary pill button + low-emphasis Reset text button
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = onPrimaryAction,
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .widthIn(min = 180.dp, max = 260.dp)
                        .heightIn(min = 54.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CalmBlue,
                        contentColor = PureWhite
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp
                    )
                ) {
                    Text(
                        text = primaryButtonText,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(
                    onClick = onReset,
                    enabled = uiState.isResetAvailable,
                    modifier = Modifier
                        .widthIn(min = 120.dp)
                        .heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MutedSlate,
                        disabledContentColor = MutedSlate.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.action_reset),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun PhaseHeaderPill(
    title: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = PureWhite,
        border = BorderStroke(1.dp, SoftMist)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun PomodoroWorkIdlePreview() {
    val sampleTask = PomodoroTask(
        id = "task-1",
        title = "Read Chapter 4 — Algorithms",
        category = TaskCategory.Study,
        estimatedPomodoros = 4,
        completedPomodoros = 2
    )
    PomodoroTheme {
        PomodoroScreen(
            uiState = PomodoroUiState(
                phase = TimerPhase.Work,
                remainingSeconds = TimerPhase.Work.durationSeconds,
                status = TimerStatus.Idle,
                taskTracking = TaskTrackingSnapshot(
                    tasks = listOf(sampleTask),
                    activeTaskId = sampleTask.id
                )
            ),
            onPrimaryAction = {},
            onReset = {},
            onOpenTasks = {},
            onClearActiveTask = {}
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun PomodoroBreakRunningPreview() {
    PomodoroTheme {
        PomodoroScreen(
            uiState = PomodoroUiState(
                phase = TimerPhase.Break,
                remainingSeconds = 215,
                status = TimerStatus.Running
            ),
            onPrimaryAction = {},
            onReset = {},
            onOpenTasks = {},
            onClearActiveTask = {}
        )
    }
}
