package com.pomodoro.focus

import android.app.Application
import com.pomodoro.focus.data.SharedPrefsTaskTrackingRepository
import com.pomodoro.focus.data.TaskTrackingRepository
import com.pomodoro.focus.notification.AndroidTimerNotifier
import com.pomodoro.focus.notification.TimerNotifier

class PomodoroApplication : Application() {

    lateinit var timerNotifier: TimerNotifier
        private set

    lateinit var taskRepository: TaskTrackingRepository
        private set

    override fun onCreate() {
        super.onCreate()
        timerNotifier = AndroidTimerNotifier(this)
        timerNotifier.createNotificationChannel()
        taskRepository = SharedPrefsTaskTrackingRepository(this)
    }
}
