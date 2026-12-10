package com.pomodoro.focus

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.pomodoro.focus.ui.PomodoroRoute
import com.pomodoro.focus.ui.theme.PomodoroTheme
import com.pomodoro.focus.viewmodel.PomodoroViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: PomodoroViewModel by viewModels {
        val app = application as PomodoroApplication
        PomodoroViewModel.factory(
            timerNotifier = app.timerNotifier,
            taskRepository = app.taskRepository
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            )
        )

        setContent {
            PomodoroTheme {
                PomodoroRoute(viewModel = viewModel)
            }
        }
    }
}
