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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pomodoro.focus.R
import com.pomodoro.focus.model.CategoryTimeSummary
import com.pomodoro.focus.model.CompletedSessionRecord
import com.pomodoro.focus.model.PomodoroTask
import com.pomodoro.focus.model.TaskCategory
import com.pomodoro.focus.model.TaskTrackingSnapshot
import com.pomodoro.focus.model.TimerPhase
import com.pomodoro.focus.model.formatMinutesSummary
import com.pomodoro.focus.ui.theme.CalmBlue
import com.pomodoro.focus.ui.theme.DeepSlate
import com.pomodoro.focus.ui.theme.MutedSlate
import com.pomodoro.focus.ui.theme.PureWhite
import com.pomodoro.focus.ui.theme.SoftMist
import com.pomodoro.focus.ui.theme.SoftOffWhite
import com.pomodoro.focus.ui.theme.TagWorkSurface

private const val TAB_TASKS = 0
private const val TAB_TIME_BY_TAG = 1

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskTrackingSheet(
    tracking: TaskTrackingSnapshot,
    onAddTask: (title: String, category: TaskCategory, estimatedPomodoros: Int) -> Unit,
    onSelectTask: (String?) -> Unit,
    onToggleTaskCompleted: (String) -> Unit,
    onUpdateTaskEstimate: (String, Int) -> Unit,
    onDeleteTask: (String) -> Unit,
    onSelectCategoryFilter: (TaskCategory?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_TASKS) }
    var draftTitle by rememberSaveable { mutableStateOf("") }
    var draftCategoryName by rememberSaveable { mutableStateOf(TaskCategory.Work.name) }
    var draftEstimate by rememberSaveable { mutableIntStateOf(PomodoroTask.DEFAULT_ESTIMATED_POMODOROS) }

    val draftCategory = TaskCategory.entries.firstOrNull { it.name == draftCategoryName }
        ?: TaskCategory.Work

    val submitNewTask = {
        val trimmed = draftTitle.trim()
        if (trimmed.isNotEmpty()) {
            onAddTask(trimmed, draftCategory, draftEstimate)
            draftTitle = ""
            draftEstimate = PomodoroTask.DEFAULT_ESTIMATED_POMODOROS
        }
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.tasks_sheet_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = DeepSlate
                )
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
                        text = stringResource(R.string.tasks_done_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SheetTabBar(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it }
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (selectedTab == TAB_TASKS) {
                AddTaskCard(
                    title = draftTitle,
                    onTitleChange = { draftTitle = it },
                    selectedCategory = draftCategory,
                    onSelectCategory = { draftCategoryName = it.name },
                    estimate = draftEstimate,
                    onEstimateChange = { draftEstimate = it },
                    onSubmit = submitNewTask
                )

                Spacer(modifier = Modifier.height(20.dp))

                CategoryFilterRow(
                    selectedFilter = tracking.selectedCategoryFilter,
                    onSelectFilter = onSelectCategoryFilter
                )

                Spacer(modifier = Modifier.height(14.dp))

                val displayedTasks = tracking.filteredTasks
                if (displayedTasks.isEmpty()) {
                    EmptyStateBanner(
                        message = stringResource(
                            if (tracking.tasks.isEmpty()) {
                                R.string.tasks_empty_list
                            } else {
                                R.string.tasks_empty_filter
                            }
                        )
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        displayedTasks.forEach { task ->
                            TaskRowCard(
                                task = task,
                                isActive = task.id == tracking.activeTaskId,
                                onSelect = {
                                    if (task.id == tracking.activeTaskId) {
                                        onSelectTask(null)
                                    } else {
                                        onSelectTask(task.id)
                                    }
                                },
                                onToggleCompleted = { onToggleTaskCompleted(task.id) },
                                onChangeEstimate = { newEstimate ->
                                    onUpdateTaskEstimate(task.id, newEstimate)
                                },
                                onDelete = { onDeleteTask(task.id) }
                            )
                        }
                    }
                }
            } else {
                CategoryTimeSummarySection(tracking = tracking)
            }
        }
    }
}

@Composable
private fun SheetTabBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        color = SoftOffWhite,
        border = BorderStroke(1.dp, SoftMist)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SheetTabButton(
                label = stringResource(R.string.tasks_tab_tasks),
                selected = selectedTab == TAB_TASKS,
                onClick = { onSelectTab(TAB_TASKS) },
                modifier = Modifier.weight(1f)
            )
            SheetTabButton(
                label = stringResource(R.string.tasks_tab_time_by_tag),
                selected = selectedTab == TAB_TIME_BY_TAG,
                onClick = { onSelectTab(TAB_TIME_BY_TAG) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SheetTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) PureWhite else SoftOffWhite,
        border = if (selected) BorderStroke(1.dp, SoftMist) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) DeepSlate else MutedSlate,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddTaskCard(
    title: String,
    onTitleChange: (String) -> Unit,
    selectedCategory: TaskCategory,
    onSelectCategory: (TaskCategory) -> Unit,
    estimate: Int,
    onEstimateChange: (Int) -> Unit,
    onSubmit: () -> Unit
) {
    val workMinutesPerBlock = TimerPhase.Work.durationSeconds / 60
    val estimatedTimeText = formatMinutesSummary(estimate * workMinutesPerBlock)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SoftOffWhite,
        border = BorderStroke(1.dp, SoftMist)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = onTitleChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.tasks_input_placeholder),
                        color = MutedSlate
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PureWhite,
                    unfocusedContainerColor = PureWhite,
                    focusedBorderColor = CalmBlue,
                    unfocusedBorderColor = SoftMist,
                    focusedTextColor = DeepSlate,
                    unfocusedTextColor = DeepSlate
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit() })
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.tasks_category_label),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MutedSlate
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaskCategory.entries.forEach { category ->
                    SelectableCategoryChip(
                        label = categoryLabel(category),
                        selected = category == selectedCategory,
                        category = category,
                        onClick = { onSelectCategory(category) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tasks_estimate_label),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MutedSlate
                    )
                    Text(
                        text = stringResource(
                            R.string.tasks_estimate_summary,
                            estimate,
                            estimatedTimeText
                        ),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = DeepSlate
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircleStepperButton(
                        iconRes = R.drawable.ic_remove,
                        contentDescription = stringResource(R.string.tasks_decrease_estimate_description),
                        enabled = estimate > PomodoroTask.MIN_ESTIMATED_POMODOROS,
                        onClick = { onEstimateChange(estimate - 1) }
                    )
                    CircleStepperButton(
                        iconRes = R.drawable.ic_add,
                        contentDescription = stringResource(R.string.tasks_increase_estimate_description),
                        enabled = estimate < PomodoroTask.MAX_ESTIMATED_POMODOROS,
                        onClick = { onEstimateChange(estimate + 1) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onSubmit,
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CalmBlue,
                    contentColor = PureWhite,
                    disabledContainerColor = SoftMist,
                    disabledContentColor = MutedSlate
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp
                )
            ) {
                Text(
                    text = stringResource(R.string.tasks_add_button),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun CircleStepperButton(
    iconRes: Int,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.size(48.dp),
        shape = CircleShape,
        color = PureWhite,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryFilterRow(
    selectedFilter: TaskCategory?,
    onSelectFilter: (TaskCategory?) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SelectableCategoryChip(
            label = stringResource(R.string.tasks_filter_all),
            selected = selectedFilter == null,
            category = null,
            onClick = { onSelectFilter(null) }
        )
        TaskCategory.entries.forEach { category ->
            SelectableCategoryChip(
                label = categoryLabel(category),
                selected = selectedFilter == category,
                category = category,
                onClick = { onSelectFilter(category) }
            )
        }
    }
}

@Composable
private fun SelectableCategoryChip(
    label: String,
    selected: Boolean,
    category: TaskCategory?,
    onClick: () -> Unit
) {
    val (accentColor, tintSurface) = if (category != null) {
        categoryColors(category)
    } else {
        CalmBlue to TagWorkSurface
    }

    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) tintSurface else PureWhite,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else SoftMist
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) accentColor else MutedSlate,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TaskRowCard(
    task: PomodoroTask,
    isActive: Boolean,
    onSelect: () -> Unit,
    onToggleCompleted: () -> Unit,
    onChangeEstimate: (Int) -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) TagWorkSurface.copy(alpha = 0.55f) else PureWhite,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) CalmBlue else SoftMist
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleCompleted,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .then(
                                if (task.isCompleted) {
                                    Modifier.background(CalmBlue)
                                } else {
                                    Modifier
                                        .background(PureWhite)
                                        .border(1.5.dp, MutedSlate, CircleShape)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (task.isCompleted) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = stringResource(R.string.tasks_toggle_done_description),
                                tint = PureWhite,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 2.dp)
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null
                        ),
                        color = if (task.isCompleted) MutedSlate else DeepSlate,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    CategoryTagPill(category = task.category)
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.tasks_delete_description),
                        tint = MutedSlate,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PomodoroEstimateCircles(
                    completedCount = task.completedPomodoros,
                    estimatedCount = task.estimatedPomodoros,
                    modifier = Modifier.weight(1f)
                )

                if (isActive) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { onChangeEstimate(task.estimatedPomodoros - 1) },
                            enabled = task.estimatedPomodoros > PomodoroTask.MIN_ESTIMATED_POMODOROS,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_remove),
                                contentDescription = stringResource(R.string.tasks_decrease_estimate_description),
                                tint = if (task.estimatedPomodoros > PomodoroTask.MIN_ESTIMATED_POMODOROS) {
                                    DeepSlate
                                } else {
                                    MutedSlate.copy(alpha = 0.35f)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onChangeEstimate(task.estimatedPomodoros + 1) },
                            enabled = task.estimatedPomodoros < PomodoroTask.MAX_ESTIMATED_POMODOROS,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = stringResource(R.string.tasks_increase_estimate_description),
                                tint = if (task.estimatedPomodoros < PomodoroTask.MAX_ESTIMATED_POMODOROS) {
                                    DeepSlate
                                } else {
                                    MutedSlate.copy(alpha = 0.35f)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTimeSummarySection(
    tracking: TaskTrackingSnapshot
) {
    val summaries = tracking.categorySummaries
    if (summaries.isEmpty()) {
        EmptyStateBanner(message = stringResource(R.string.summary_empty))
        return
    }

    val totalSessionsLabel = if (tracking.totalCompletedSessions == 1) {
        stringResource(R.string.summary_single_session)
    } else {
        stringResource(R.string.summary_sessions_count, tracking.totalCompletedSessions)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = SoftOffWhite,
        border = BorderStroke(1.dp, SoftMist)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = stringResource(R.string.summary_total_focus_title),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = formatMinutesSummary(tracking.totalFocusedMinutes),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 28.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = DeepSlate
                )
                Text(
                    text = totalSessionsLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    Text(
        text = stringResource(R.string.summary_breakdown_title),
        style = MaterialTheme.typography.titleMedium,
        color = DeepSlate
    )

    Spacer(modifier = Modifier.height(12.dp))

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        summaries.forEach { summary ->
            CategorySummaryRow(summary = summary)
        }
    }

    if (tracking.sessionHistory.isNotEmpty()) {
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 20.dp),
            color = SoftMist
        )

        Text(
            text = stringResource(R.string.summary_recent_sessions_title),
            style = MaterialTheme.typography.titleMedium,
            color = DeepSlate
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tracking.sessionHistory.take(8).forEach { record ->
                RecentSessionRow(record = record)
            }
        }
    }
}

@Composable
private fun CategorySummaryRow(summary: CategoryTimeSummary) {
    val (accentColor, _) = categoryColors(summary.category)
    val sessionsText = if (summary.completedSessions == 1) {
        stringResource(R.string.summary_single_session)
    } else {
        stringResource(R.string.summary_sessions_count, summary.completedSessions)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CategoryTagPill(category = summary.category)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = sessionsText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = MutedSlate
                )
                Text(
                    text = formatMinutesSummary(summary.totalMinutes),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = DeepSlate
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(SoftMist)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(summary.shareFraction.coerceAtLeast(0.04f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(accentColor)
            )
        }
    }
}

@Composable
private fun RecentSessionRow(record: CompletedSessionRecord) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SoftOffWhite,
        border = BorderStroke(1.dp, SoftMist)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CategoryTagPill(category = record.category)
            Text(
                text = record.taskTitle ?: stringResource(R.string.summary_untitled_session),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = DeepSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatMinutesSummary(record.durationMinutes),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate
            )
        }
    }
}

@Composable
private fun EmptyStateBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SoftOffWhite,
        border = BorderStroke(1.dp, SoftMist)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSlate,
            modifier = Modifier.padding(18.dp)
        )
    }
}
