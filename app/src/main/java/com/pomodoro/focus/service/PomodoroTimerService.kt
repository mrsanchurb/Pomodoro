package com.pomodoro.focus.service

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.pomodoro.focus.PomodoroApplication
import com.pomodoro.focus.engine.TimerServiceController
import com.pomodoro.focus.model.PomodoroUiState
import com.pomodoro.focus.model.TimerStatus
import com.pomodoro.focus.notification.AndroidTimerNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class PomodoroTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateObservationJob: Job? = null
    private var isInForeground = false

    private val app: PomodoroApplication
        get() = application as PomodoroApplication

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        observeTimerState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Satisfy Android's foreground service start contract immediately before handling commands.
        promoteToForeground(app.timerEngine.uiState.value)

        when (intent?.action) {
            ACTION_PAUSE -> app.timerEngine.pause()
            ACTION_RESUME -> app.timerEngine.startOrResume()
            ACTION_SKIP -> app.timerEngine.skip()
            ACTION_STOP -> {
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            ACTION_SYNC, null -> Unit
        }

        val currentState = app.timerEngine.uiState.value
        if (currentState.status == TimerStatus.Idle) {
            stopForegroundAndSelf()
        } else {
            app.timerNotifier.updateOngoingNotification(currentState)
        }

        return START_NOT_STICKY
    }

    private fun observeTimerState() {
        stateObservationJob?.cancel()
        stateObservationJob = serviceScope.launch {
            app.timerEngine.uiState.collectLatest { state ->
                if (!isInForeground) return@collectLatest

                if (state.status == TimerStatus.Idle) {
                    stopForegroundAndSelf()
                } else {
                    app.timerNotifier.updateOngoingNotification(state)
                }
            }
        }
    }

    private fun promoteToForeground(state: PomodoroUiState) {
        val notification = app.timerNotifier.buildOngoingNotification(state)
        val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            AndroidTimerNotifier.ONGOING_NOTIFICATION_ID,
            notification,
            foregroundServiceType
        )
        isInForeground = true
    }

    private fun stopForegroundAndSelf() {
        isInForeground = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        isInForeground = false
        stateObservationJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SYNC = "com.pomodoro.focus.action.SYNC"
        const val ACTION_PAUSE = "com.pomodoro.focus.action.PAUSE"
        const val ACTION_RESUME = "com.pomodoro.focus.action.RESUME"
        const val ACTION_SKIP = "com.pomodoro.focus.action.SKIP"
        const val ACTION_STOP = "com.pomodoro.focus.action.STOP"

        fun createActionIntent(context: Context, action: String): Intent {
            return Intent(context, PomodoroTimerService::class.java).apply {
                this.action = action
            }
        }
    }
}

class AndroidTimerServiceController(context: Context) : TimerServiceController {

    private val appContext: Context = context.applicationContext

    override fun startForegroundTimer() {
        val intent = PomodoroTimerService.createActionIntent(
            context = appContext,
            action = PomodoroTimerService.ACTION_SYNC
        )
        try {
            ContextCompat.startForegroundService(appContext, intent)
        } catch (exception: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                exception is ForegroundServiceStartNotAllowedException
            ) {
                // Gracefully keep the in-process timer ticking if OS background start restrictions block FGS start.
            } else {
                throw exception
            }
        }
    }

    override fun stopForegroundTimer() {
        appContext.stopService(Intent(appContext, PomodoroTimerService::class.java))
    }
}
