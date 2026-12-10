package com.pomodoro.focus.notification

import android.Manifest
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
import com.pomodoro.focus.model.TimerPhase

interface TimerNotifier {
    fun createNotificationChannel()
    fun showSessionCompleteNotification(
        completedPhase: TimerPhase,
        activeTaskTitle: String? = null
    )
}

class AndroidTimerNotifier(context: Context) : TimerNotifier {

    private val appContext: Context = context.applicationContext

    override fun createNotificationChannel() {
        val channelName = appContext.getString(R.string.notification_channel_name)
        val channelDescription = appContext.getString(R.string.notification_channel_description)
        val channel = NotificationChannel(
            CHANNEL_ID,
            channelName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = channelDescription
            enableVibration(true)
        }

        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    override fun showSessionCompleteNotification(
        completedPhase: TimerPhase,
        activeTaskTitle: String?
    ) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val title = when (completedPhase) {
            TimerPhase.Work -> appContext.getString(R.string.notification_work_complete_title)
            TimerPhase.Break -> appContext.getString(R.string.notification_break_complete_title)
        }

        val body = when (completedPhase) {
            TimerPhase.Work -> if (!activeTaskTitle.isNullOrBlank()) {
                appContext.getString(R.string.notification_work_complete_task_body, activeTaskTitle)
            } else {
                appContext.getString(R.string.notification_work_complete_body)
            }
            TimerPhase.Break -> appContext.getString(R.string.notification_break_complete_body)
        }

        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            appContext,
            PENDING_INTENT_REQUEST_CODE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_timer)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val CHANNEL_ID = "pomodoro_timer_completion"
        private const val NOTIFICATION_ID = 1001
        private const val PENDING_INTENT_REQUEST_CODE = 100
    }
}
