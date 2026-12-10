package com.pomodoro.focus.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pomodoro.focus.R
import com.pomodoro.focus.model.PomodoroTask
import com.pomodoro.focus.model.TaskCategory
import com.pomodoro.focus.ui.theme.CalmBlue
import com.pomodoro.focus.ui.theme.DeepSlate
import com.pomodoro.focus.ui.theme.MutedSlate
import com.pomodoro.focus.ui.theme.PureWhite
import com.pomodoro.focus.ui.theme.SoftMist
import com.pomodoro.focus.ui.theme.TagCreativeSurface
import com.pomodoro.focus.ui.theme.TagCreativeText
import com.pomodoro.focus.ui.theme.TagPersonalSurface
import com.pomodoro.focus.ui.theme.TagPersonalText
import com.pomodoro.focus.ui.theme.TagReadingSurface
import com.pomodoro.focus.ui.theme.TagReadingText
import com.pomodoro.focus.ui.theme.TagStudySurface
import com.pomodoro.focus.ui.theme.TagStudyText
import com.pomodoro.focus.ui.theme.TagWorkSurface
import com.pomodoro.focus.ui.theme.TagWorkText

@Composable
fun categoryLabel(category: TaskCategory): String = when (category) {
    TaskCategory.Work -> stringResource(R.string.category_work)
    TaskCategory.Study -> stringResource(R.string.category_study)
    TaskCategory.Reading -> stringResource(R.string.category_reading)
    TaskCategory.Personal -> stringResource(R.string.category_personal)
    TaskCategory.Creative -> stringResource(R.string.category_creative)
}

fun categoryColors(category: TaskCategory): Pair<Color, Color> = when (category) {
    TaskCategory.Work -> TagWorkText to TagWorkSurface
    TaskCategory.Study -> TagStudyText to TagStudySurface
    TaskCategory.Reading -> TagReadingText to TagReadingSurface
    TaskCategory.Personal -> TagPersonalText to TagPersonalSurface
    TaskCategory.Creative -> TagCreativeText to TagCreativeSurface
}

@Composable
fun CategoryTagPill(
    category: TaskCategory,
    modifier: Modifier = Modifier
) {
    val (accentColor, surfaceColor) = categoryColors(category)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = surfaceColor
    ) {
        Text(
            text = categoryLabel(category),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium
            ),
            color = accentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PomodoroEstimateCircles(
    completedCount: Int,
    estimatedCount: Int,
    modifier: Modifier = Modifier
) {
    val totalCircles = maxOf(completedCount, estimatedCount)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            repeat(totalCircles) { index ->
                val isFilled = index < completedCount
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .then(
                            if (isFilled) {
                                Modifier.background(CalmBlue)
                            } else {
                                Modifier
                                    .background(PureWhite)
                                    .border(1.5.dp, SoftMist, CircleShape)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isFilled) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.tasks_progress_fraction, completedCount, estimatedCount),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            ),
            color = MutedSlate,
            maxLines = 1
        )
    }
}

@Composable
fun ActiveTaskFocusCard(
    activeTask: PomodoroTask?,
    onOpenTasks: () -> Unit,
    onClearActiveTask: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenTasks),
        shape = RoundedCornerShape(20.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, if (activeTask != null) CalmBlue.copy(alpha = 0.35f) else SoftMist)
    ) {
        if (activeTask == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(TagWorkSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        tint = CalmBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tasks_active_empty_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = DeepSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.tasks_active_empty_subtitle),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = MutedSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryTagPill(category = activeTask.category)
                    if (activeTask.isGoalReached) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.tasks_goal_reached),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = CalmBlue,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = onClearActiveTask,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.tasks_clear_active_description),
                            tint = MutedSlate,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = activeTask.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = DeepSlate,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 10.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                PomodoroEstimateCircles(
                    completedCount = activeTask.completedPomodoros,
                    estimatedCount = activeTask.estimatedPomodoros,
                    modifier = Modifier.padding(end = 10.dp)
                )
            }
        }
    }
}
