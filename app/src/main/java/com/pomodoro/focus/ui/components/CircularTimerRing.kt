package com.pomodoro.focus.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pomodoro.focus.ui.theme.CalmBlue
import com.pomodoro.focus.ui.theme.PhaseLabelTextStyle
import com.pomodoro.focus.ui.theme.PureWhite
import com.pomodoro.focus.ui.theme.SoftMist
import com.pomodoro.focus.ui.theme.TimerDigitsTextStyle

private const val RING_ANIMATION_DURATION_MS = 300
private const val START_ANGLE_TOP = -90f
private const val FULL_CIRCLE_DEGREES = 360f

@Composable
fun CircularTimerRing(
    progress: Float,
    phaseLabel: String,
    formattedTime: String,
    accessibilityDescription: String,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 5.dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(
            durationMillis = RING_ANIMATION_DURATION_MS,
            easing = FastOutSlowInEasing
        ),
        label = "timer_ring_progress"
    )

    val strokeWidthPx = with(LocalDensity.current) { strokeWidth.toPx() }
    val ringStroke = remember(strokeWidthPx) {
        Stroke(
            width = strokeWidthPx,
            cap = StrokeCap.Round
        )
    }

    Surface(
        modifier = modifier
            .widthIn(min = 220.dp, max = 300.dp)
            .aspectRatio(1f)
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityDescription
            },
        shape = CircleShape,
        color = PureWhite,
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = strokeWidthPx / 2f
                val arcSize = Size(
                    width = size.width - strokeWidthPx,
                    height = size.height - strokeWidthPx
                )
                val topLeft = Offset(inset, inset)

                // Inactive background track
                drawArc(
                    color = SoftMist,
                    startAngle = 0f,
                    sweepAngle = FULL_CIRCLE_DEGREES,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = ringStroke
                )

                // Active progress arc depleting smoothly
                if (animatedProgress > 0f) {
                    drawArc(
                        color = CalmBlue,
                        startAngle = START_ANGLE_TOP,
                        sweepAngle = FULL_CIRCLE_DEGREES * animatedProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = ringStroke
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = phaseLabel,
                    style = PhaseLabelTextStyle,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = formattedTime,
                    style = TimerDigitsTextStyle,
                    maxLines = 1
                )
            }
        }
    }
}
