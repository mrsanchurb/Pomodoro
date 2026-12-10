package com.pomodoro.focus

import android.app.Application
import android.os.SystemClock
import com.pomodoro.focus.data.SharedPrefsTimerSettingsRepository
import com.pomodoro.focus.data.TimerSettingsRepository
import com.pomodoro.focus.engine.ElapsedTimeProvider
import com.pomodoro.focus.engine.PomodoroTimerEngine
import com.pomodoro.focus.engine.TimerServiceController
import com.pomodoro.focus.notification.AndroidTimerNotifier
import com.pomodoro.focus.notification.TimerNotifier
import com.pomodoro.focus.service.AndroidTimerServiceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class PomodoroApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var timerNotifier: TimerNotifier
        private set

    lateinit var settingsRepository: TimerSettingsRepository
        private set

    lateinit var serviceController: TimerServiceController
        private set

    lateinit var timerEngine: PomodoroTimerEngine
        private set

    override fun onCreate() {
        super.onCreate()
        timerNotifier = AndroidTimerNotifier(this)
        timerNotifier.createNotificationChannels()

        settingsRepository = SharedPrefsTimerSettingsRepository(this)
        serviceController = AndroidTimerServiceController(this)
        timerEngine = PomodoroTimerEngine(
            scope = applicationScope,
            timerNotifier = timerNotifier,
            settingsRepository = settingsRepository,
            timeProvider = ElapsedTimeProvider { SystemClock.elapsedRealtime() },
            serviceController = serviceController
        )
    }
}
