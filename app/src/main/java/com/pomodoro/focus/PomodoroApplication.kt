package com.pomodoro.focus

import android.app.Application
import com.pomodoro.focus.notification.AndroidTimerNotifier
import com.pomodoro.focus.notification.TimerNotifier

class PomodoroApplication : Application() {

    lateinit var timerNotifier: TimerNotifier
        private set

    override fun onCreate() {
        super.onCreate()
        timerNotifier = AndroidTimerNotifier(this)
        timerNotifier.createNotificationChannel()
    }
}
