package com.pomodoro.focus.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val CalmDaylightColorScheme = lightColorScheme(
    primary = CalmBlue,
    onPrimary = PureWhite,
    background = SoftOffWhite,
    onBackground = DeepSlate,
    surface = PureWhite,
    onSurface = DeepSlate,
    surfaceVariant = SoftMist,
    onSurfaceVariant = MutedSlate,
    outline = SoftMist
)

@Composable
fun PomodoroTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CalmDaylightColorScheme,
        typography = PomodoroTypography,
        content = content
    )
}
