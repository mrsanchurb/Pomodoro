# Pomodoro Focus Timer (Android)

A native Android Pomodoro focus timer built with **Kotlin**, **Jetpack Compose**, and **Kotlin Coroutines**, following the **Calm Daylight Minimalism** specification in `description.md` and the engineering guidelines in `avoid.md`.

## Features
- **25-Minute Work Sessions** (`25:00`) and **5-Minute Short Breaks** (`05:00`)
- **Automatic Phase Transitions** (`Work` → `Break` → `Work`) when the countdown hits `00:00`
- **Essential Controls:** Start, Pause, Resume, and Reset
- **Task & Session Tracking:**
  - **Simple Task List:** Type a task goal right before starting the timer so every 25-minute block has a clear focus target, shown directly on the main screen.
  - **Pomodoro Estimates:** Assign `1–12` estimated 25-minute sessions per task and watch completed circles tick off automatically as each work session finishes.
  - **Categories & Time Breakdown:** Tag tasks under **Work**, **Study**, **Reading**, **Personal**, or **Creative**, filter tasks by category, and view a proportional **Time by Tag** breakdown plus recent session history to see where your time goes.
- **Calm Daylight Minimalism UI:**
  - Soft Off-White (`#F8F9FA`) canvas, Pure White (`#FFFFFF`) elevated circular card & task cards, Deep Slate (`#1E293B`) primary text, Muted Slate (`#64748B`) secondary text, Calm Blue (`#3B82F6`) active ring & primary CTA, Soft Mist (`#E2E8F0`) ring track, plus soft pastel daylight category tags.
  - Tabular figures (`tnum`) so digits never jitter horizontally while counting down.
  - Responsive scrollable layouts with ≥ `48dp` touch targets and subtle `300ms` progress animation.
- **Local Completion Notifications:**
  - Dedicated high-priority `NotificationChannel` created on app startup, including the active task name when a work session finishes.
  - Android 13+ (`POST_NOTIFICATIONS`) runtime permission handling without requesting unnecessary permissions.
  - `PendingIntent` with `singleTop` launch mode to return directly to the active timer screen.

## Architecture
- `PomodoroApplication`: Registers the local notification channel and initializes `SharedPrefsTaskTrackingRepository` at startup.
- `model/PomodoroModels.kt` & `model/TaskModels.kt`: Immutable `PomodoroUiState`, `PomodoroTask`, `TaskCategory`, `CompletedSessionRecord`, `CategoryTimeSummary`, and `TaskTrackingSnapshot`.
- `data/TaskTrackingRepository.kt`: Local persistence for tasks, active focus task, and completed session history via `SharedPreferences`.
- `viewmodel/PomodoroViewModel.kt`: Centralized `StateFlow<PomodoroUiState>` surviving configuration changes, with a coroutine countdown loop that automatically ticks off Pomodoro circles and logs category sessions on completion.
- `notification/TimerNotificationManager.kt`: `TimerNotifier` interface + `AndroidTimerNotifier` using `applicationContext` to prevent memory leaks.
- `ui/PomodoroScreen.kt`, `ui/components/CircularTimerRing.kt`, `ui/components/TaskTrackingComponents.kt`, & `ui/components/TaskTrackingSheet.kt`: Stateless Composables with zero business logic inside UI functions.

## Opening & Running
1. Open this folder in **Android Studio** (Ladybug / Meerkat or newer with JDK 17 and Android SDK 35).
2. Let Android Studio sync Gradle automatically (uses Gradle `8.9` via `gradle/wrapper/gradle-wrapper.properties`).
3. Run unit tests (`app/src/test/java/com/pomodoro/focus/viewmodel/PomodoroViewModelTest.kt`) or deploy to a physical Android device (API 26+).
