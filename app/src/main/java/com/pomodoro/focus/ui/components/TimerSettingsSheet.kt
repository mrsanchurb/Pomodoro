package com.pomodoro.focus.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pomodoro.focus.R
import com.pomodoro.focus.model.TimerSettings
import com.pomodoro.focus.ui.theme.CalmBlue
import com.pomodoro.focus.ui.theme.DeepSlate
import com.pomodoro.focus.ui.theme.MutedSlate
import com.pomodoro.focus.ui.theme.PureWhite
import com.pomodoro.focus.ui.theme.SoftMist
import com.pomodoro.focus.ui.theme.SoftOffWhite
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerSettingsSheet(
    settings: TimerSettings,
    isTimerActive: Boolean,
    onWorkMinutesChange: (Int) -> Unit,
    onShortBreakMinutesChange: (Int) -> Unit,
    onLongBreakMinutesChange: (Int) -> Unit,
    onAutoStartChange: (Boolean) -> Unit,
    onRestoreDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PureWhite,
        contentColor = DeepSlate
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = DeepSlate
            )

            if (isTimerActive) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.settings_active_timer_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            DurationSettingControl(
                title = stringResource(R.string.settings_work_duration),
                minutes = settings.workDurationMinutes,
                minMinutes = TimerSettings.MIN_WORK_MINUTES,
                maxMinutes = TimerSettings.MAX_WORK_MINUTES,
                onMinutesChange = onWorkMinutesChange
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = SoftMist
            )

            DurationSettingControl(
                title = stringResource(R.string.settings_short_break_duration),
                minutes = settings.shortBreakDurationMinutes,
                minMinutes = TimerSettings.MIN_SHORT_BREAK_MINUTES,
                maxMinutes = TimerSettings.MAX_SHORT_BREAK_MINUTES,
                onMinutesChange = onShortBreakMinutesChange
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = SoftMist
            )

            DurationSettingControl(
                title = stringResource(R.string.settings_long_break_duration),
                subtitle = stringResource(R.string.settings_long_break_hint),
                minutes = settings.longBreakDurationMinutes,
                minMinutes = TimerSettings.MIN_LONG_BREAK_MINUTES,
                maxMinutes = TimerSettings.MAX_LONG_BREAK_MINUTES,
                onMinutesChange = onLongBreakMinutesChange
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = SoftMist
            )

            AutoStartSettingRow(
                autoStartEnabled = settings.autoStartNextSession,
                onAutoStartChange = onAutoStartChange
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onRestoreDefaults,
                    enabled = !settings.isDefault,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MutedSlate,
                        disabledContentColor = MutedSlate.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.settings_restore_defaults),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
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
                        text = stringResource(R.string.settings_done),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DurationSettingControl(
    title: String,
    minutes: Int,
    minMinutes: Int,
    maxMinutes: Int,
    onMinutesChange: (Int) -> Unit,
    subtitle: String? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = DeepSlate
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = SoftOffWhite,
                border = BorderStroke(1.dp, SoftMist)
            ) {
                Text(
                    text = stringResource(R.string.settings_minutes_value, minutes),
                    style = MaterialTheme.typography.labelLarge,
                    color = CalmBlue,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        if (subtitle != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StepperIconButton(
                iconRes = R.drawable.ic_remove,
                contentDescription = stringResource(R.string.settings_decrease_description, title),
                enabled = minutes > minMinutes,
                onClick = { onMinutesChange((minutes - 1).coerceAtLeast(minMinutes)) }
            )

            Slider(
                value = minutes.toFloat(),
                onValueChange = { onMinutesChange(it.roundToInt().coerceIn(minMinutes, maxMinutes)) },
                valueRange = minMinutes.toFloat()..maxMinutes.toFloat(),
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = CalmBlue,
                    activeTrackColor = CalmBlue,
                    inactiveTrackColor = SoftMist
                )
            )

            StepperIconButton(
                iconRes = R.drawable.ic_add,
                contentDescription = stringResource(R.string.settings_increase_description, title),
                enabled = minutes < maxMinutes,
                onClick = { onMinutesChange((minutes + 1).coerceAtMost(maxMinutes)) }
            )
        }
    }
}

@Composable
private fun StepperIconButton(
    iconRes: Int,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        color = SoftOffWhite,
        border = BorderStroke(1.dp, SoftMist)
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = if (enabled) DeepSlate else MutedSlate.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
private fun AutoStartSettingRow(
    autoStartEnabled: Boolean,
    onAutoStartChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_auto_start_title),
                style = MaterialTheme.typography.titleMedium,
                color = DeepSlate
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(
                    if (autoStartEnabled) {
                        R.string.settings_auto_start_on_subtitle
                    } else {
                        R.string.settings_auto_start_off_subtitle
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate
            )
        }

        Switch(
            checked = autoStartEnabled,
            onCheckedChange = onAutoStartChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = CalmBlue,
                uncheckedThumbColor = PureWhite,
                uncheckedTrackColor = SoftMist,
                uncheckedBorderColor = SoftMist
            )
        )
    }
}
