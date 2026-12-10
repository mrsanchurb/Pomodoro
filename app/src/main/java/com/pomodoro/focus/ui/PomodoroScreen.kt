package com.pomodoro.focus.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pomodoro.focus.R
import com.pomodoro.focus.model.PomodoroUiState
import com.pomodoro.focus.model.TimerPhase
import com.pomodoro.focus.model.TimerSettings
import com.pomodoro.focus.model.TimerStatus
import com.pomodoro.focus.ui.components.CircularTimerRing
import com.pomodoro.focus.ui.components.TimerSettingsSheet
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
    var isSettingsSheetVisible by rememberSaveable { mutableStateOf(false) }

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
        onSkip = viewModel::skip,
        onOpenSettings = { isSettingsSheetVisible = true },
        modifier = modifier
    )

    if (isSettingsSheetVisible) {
        TimerSettingsSheet(
            settings = uiState.settings,
            isTimerActive = uiState.status != TimerStatus.Idle,
            onWorkMinutesChange = viewModel::updateWorkDuration,
            onShortBreakMinutesChange = viewModel::updateShortBreakDuration,
            onLongBreakMinutesChange = viewModel::updateLongBreakDuration,
            onAutoStartChange = viewModel::updateAutoStartNextSession,
            onRestoreDefaults = viewModel::restoreDefaultSettings,
            onDismiss = { isSettingsSheetVisible = false }
        )
    }
}

@Composable
fun PomodoroScreen(
    uiState: PomodoroUiState,
    onPrimaryAction: () -> Unit,
    onReset: () -> Unit,
    onSkip: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val headerTitle = when (uiState.phase) {
        TimerPhase.Work -> stringResource(R.string.phase_header_work)
        TimerPhase.ShortBreak -> stringResource(R.string.phase_header_short_break)
        TimerPhase.LongBreak -> stringResource(R.string.phase_header_long_break)
    }

    val phaseLabel = when (uiState.phase) {
        TimerPhase.Work -> stringResource(R.string.phase_label_focus)
        TimerPhase.ShortBreak -> stringResource(R.string.phase_label_short_break)
        TimerPhase.LongBreak -> stringResource(R.string.phase_label_long_break)
    }

    val cycleCaption = when (uiState.phase) {
        TimerPhase.Work -> stringResource(
            R.string.session_progress_work,
            uiState.currentWorkSessionNumber,
            uiState.sessionsPerCycle
        )
        TimerPhase.ShortBreak -> stringResource(
            R.string.session_progress_short_break,
            uiState.completedWorkSessionsInCycle,
            uiState.sessionsPerCycle
        )
        TimerPhase.LongBreak -> stringResource(
            R.string.session_progress_long_break,
            uiState.completedWorkSessionsInCycle,
            uiState.sessionsPerCycle
        )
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
            // 1. Top Header: Centered phase indicator + Settings trigger + Cycle progress dots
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
                            onClick = onOpenSettings,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = stringResource(R.string.settings_open_description),
                                tint = MutedSlate
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                SessionCycleIndicator(
                    completedSessions = uiState.completedWorkSessionsInCycle,
                    totalSessions = uiState.sessionsPerCycle,
                    activeWorkSessionIndex = if (uiState.phase == TimerPhase.Work) {
                        uiState.completedWorkSessionsInCycle
                    } else {
                        -1
                    },
                    caption = cycleCaption
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 2. Center Visual Anchor: Circular progress ring & tabular digits
            CircularTimerRing(
                progress = uiState.progress,
                phaseLabel = phaseLabel,
                formattedTime = uiState.formattedTime,
                accessibilityDescription = ringAccessibilityDescription,
                modifier = Modifier.fillMaxWidth(0.78f)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // 3. Bottom Action Area: Primary pill button + Reset & Skip secondary actions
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

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onReset,
                        enabled = uiState.isResetAvailable,
                        modifier = Modifier
                            .widthIn(min = 88.dp)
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

                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .widthIn(min = 88.dp)
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MutedSlate
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.action_skip),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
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

@Composable
private fun SessionCycleIndicator(
    completedSessions: Int,
    totalSessions: Int,
    activeWorkSessionIndex: Int,
    caption: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(totalSessions) { index ->
                val isCompleted = index < completedSessions
                val isCurrent = index == activeWorkSessionIndex
                val dotModifier = when {
                    isCompleted -> Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(CalmBlue)
                    isCurrent -> Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(PureWhite)
                        .border(2.dp, CalmBlue, CircleShape)
                    else -> Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(SoftMist)
                }
                Box(modifier = dotModifier)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSlate
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun PomodoroWorkIdlePreview() {
    PomodoroTheme {
        PomodoroScreen(
            uiState = PomodoroUiState(
                phase = TimerPhase.Work,
                remainingSeconds = TimerSettings.DEFAULT_WORK_MINUTES * 60,
                totalDurationSeconds = TimerSettings.DEFAULT_WORK_MINUTES * 60,
                status = TimerStatus.Idle,
                completedWorkSessionsInCycle = 1
            ),
            onPrimaryAction = {},
            onReset = {},
            onSkip = {},
            onOpenSettings = {}
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun PomodoroLongBreakRunningPreview() {
    PomodoroTheme {
        PomodoroScreen(
            uiState = PomodoroUiState(
                phase = TimerPhase.LongBreak,
                remainingSeconds = 735,
                totalDurationSeconds = 900,
                status = TimerStatus.Running,
                completedWorkSessionsInCycle = 4
            ),
            onPrimaryAction = {},
            onReset = {},
            onSkip = {},
            onOpenSettings = {}
        )
    }
}
