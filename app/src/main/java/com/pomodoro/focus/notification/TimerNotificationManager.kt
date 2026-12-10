package com.pomodoro.focus.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pomodoro.focus.MainActivity
import com.pomodoro.focus.R
import com.pomodoro.focus.model.PomodoroUiState
import com.pomodoro.focus.model.TimerPhase
import com.pomodoro.focus.model.TimerStatus
import com.pomodoro.focus.service.PomodoroTimerService

data class SessionCompletionEvent(
    val completedPhase: TimerPhase,
    val nextPhase: TimerPhase,
    val nextDurationMinutes: Int,
    val autoStarted: Boolean
)

interface TimerNotifier {
    fun createNotificationChannels()
    fun showSessionCompleteNotification(event: SessionCompletionEvent)
    fun cancelCompletionNotification()
    fun buildOngoingNotification(state: PomodoroUiState): Notification
    fun updateOngoingNotification(state: PomodoroUiState)
}

class AndroidTimerNotifier(context: Context) : TimerNotifier {

    private val appContext: Context = context.applicationContext

    override fun createNotificationChannels() {
        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val completionChannel = NotificationChannel(
            CHANNEL_COMPLETION_ID,
            appContext.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = appContext.getString(R.string.notification_channel_description)
            enableVibration(true)
        }

        val ongoingChannel = NotificationChannel(
            CHANNEL_ONGOING_ID,
            appContext.getString(R.string.notification_ongoing_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = appContext.getString(R.string.notification_ongoing_channel_description)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        notificationManager.createNotificationChannel(completionChannel)
        notificationManager.createNotificationChannel(ongoingChannel)
    }

    override fun showSessionCompleteNotification(event: SessionCompletionEvent) {
        if (!canPostNotifications()) return

        val title = when {
            event.completedPhase == TimerPhase.Work && event.nextPhase == TimerPhase.LongBreak ->
                appContext.getString(R.string.notification_cycle_complete_title)
            event.completedPhase == TimerPhase.Work ->
                appContext.getString(R.string.notification_work_complete_title)
            event.completedPhase == TimerPhase.ShortBreak ->
                appContext.getString(R.string.notification_short_break_complete_title)
            else ->
                appContext.getString(R.string.notification_long_break_complete_title)
        }

        val nextPhaseLabel = when (event.nextPhase) {
            TimerPhase.Work -> appContext.getString(R.string.notification_phase_work_lower)
            TimerPhase.ShortBreak -> appContext.getString(R.string.notification_phase_short_break_lower)
            TimerPhase.LongBreak -> appContext.getString(R.string.notification_phase_long_break_lower)
        }

        val body = if (event.autoStarted) {
            appContext.getString(
                R.string.notification_session_auto_started_body,
                event.nextDurationMinutes,
                nextPhaseLabel
            )
        } else {
            appContext.getString(
                R.string.notification_session_ready_body,
                event.nextDurationMinutes,
                nextPhaseLabel
            )
        }

        val builder = NotificationCompat.Builder(appContext, CHANNEL_COMPLETION_ID)
            .setSmallIcon(R.drawable.ic_notification_timer)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(createOpenAppPendingIntent())
            .setAutoCancel(true)

        if (!event.autoStarted) {
            builder.addAction(
                R.drawable.ic_play,
                appContext.getString(R.string.action_start),
                createServiceActionPendingIntent(
                    action = PomodoroTimerService.ACTION_RESUME,
                    requestCode = REQUEST_CODE_START_NEXT
                )
            )
        }

        NotificationManagerCompat.from(appContext).notify(
            COMPLETION_NOTIFICATION_ID,
            builder.build()
        )
    }

    override fun cancelCompletionNotification() {
        NotificationManagerCompat.from(appContext).cancel(COMPLETION_NOTIFICATION_ID)
    }

    override fun buildOngoingNotification(state: PomodoroUiState): Notification {
        val phaseTitle = when (state.phase) {
            TimerPhase.Work -> appContext.getString(R.string.phase_header_work)
            TimerPhase.ShortBreak -> appContext.getString(R.string.phase_header_short_break)
            TimerPhase.LongBreak -> appContext.getString(R.string.phase_header_long_break)
        }

        val title = appContext.getString(
            R.string.notification_ongoing_title_format,
            phaseTitle,
            state.formattedTime
        )

        val contentText = when (state.status) {
            TimerStatus.Paused -> appContext.getString(
                R.string.notification_ongoing_paused_subtitle,
                state.currentWorkSessionNumber,
                state.sessionsPerCycle
            )
            TimerStatus.Running, TimerStatus.Idle -> when (state.phase) {
                TimerPhase.Work -> appContext.getString(
                    R.string.notification_ongoing_work_subtitle,
                    state.currentWorkSessionNumber,
                    state.sessionsPerCycle
                )
                TimerPhase.ShortBreak -> appContext.getString(
                    R.string.notification_ongoing_short_break_subtitle,
                    state.completedWorkSessionsInCycle,
                    state.sessionsPerCycle
                )
                TimerPhase.LongBreak -> appContext.getString(
                    R.string.notification_ongoing_long_break_subtitle
                )
            }
        }

        val elapsedSeconds = (state.totalDurationSeconds - state.remainingSeconds)
            .coerceIn(0, state.totalDurationSeconds)

        val builder = NotificationCompat.Builder(appContext, CHANNEL_ONGOING_ID)
            .setSmallIcon(R.drawable.ic_notification_timer)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(createOpenAppPendingIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setProgress(state.totalDurationSeconds, elapsedSeconds, false)

        when (state.status) {
            TimerStatus.Running -> {
                builder.addAction(
                    R.drawable.ic_pause,
                    appContext.getString(R.string.action_pause),
                    createServiceActionPendingIntent(
                        action = PomodoroTimerService.ACTION_PAUSE,
                        requestCode = REQUEST_CODE_PAUSE
                    )
                )
            }
            TimerStatus.Paused, TimerStatus.Idle -> {
                builder.addAction(
                    R.drawable.ic_play,
                    appContext.getString(R.string.action_resume),
                    createServiceActionPendingIntent(
                        action = PomodoroTimerService.ACTION_RESUME,
                        requestCode = REQUEST_CODE_RESUME
                    )
                )
            }
        }

        builder.addAction(
            R.drawable.ic_skip_next,
            appContext.getString(R.string.action_skip),
            createServiceActionPendingIntent(
                action = PomodoroTimerService.ACTION_SKIP,
                requestCode = REQUEST_CODE_SKIP
            )
        )

        return builder.build()
    }

    override fun updateOngoingNotification(state: PomodoroUiState) {
        if (!canPostNotifications()) return
        NotificationManagerCompat.from(appContext).notify(
            ONGOING_NOTIFICATION_ID,
            buildOngoingNotification(state)
        )
    }

    private fun canPostNotifications(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun createOpenAppPendingIntent(): PendingIntent {
        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            appContext,
            REQUEST_CODE_OPEN_APP,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createServiceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = PomodoroTimerService.createActionIntent(appContext, action)
        return PendingIntent.getForegroundService(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_COMPLETION_ID = "pomodoro_timer_completion"
        const val CHANNEL_ONGOING_ID = "pomodoro_timer_ongoing"
        const val COMPLETION_NOTIFICATION_ID = 1001
        const val ONGOING_NOTIFICATION_ID = 1002

        private const val REQUEST_CODE_OPEN_APP = 100
        private const val REQUEST_CODE_PAUSE = 101
        private const val REQUEST_CODE_RESUME = 102
        private const val REQUEST_CODE_SKIP = 103
        private const val REQUEST_CODE_START_NEXT = 104
    }
}
