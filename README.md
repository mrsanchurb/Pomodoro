# Pomodoro Focus Timer (Android)

A native Android Pomodoro focus timer built with **Kotlin**, **Jetpack Compose**, and **Kotlin Coroutines**, following the **Calm Daylight Minimalism** specification in `description.md` and the engineering guidelines in `avoid.md`.

## Features
- **Structured Focus Cycles & Automatic Long Breaks:**
  - Default **25-minute Work Sessions**, **5-minute Short Breaks**, and an automatic **15–30 minute Long Break** after every 4 completed work sessions.
  - Visual 4-session cycle progress indicator on the main screen.
- **Custom Durations & Auto-Start Toggle:**
  - Tap the top-right settings button to customize Work (`1–90 min`), Short Break (`1–30 min`), and Long Break (`15–30 min`) durations, persisted locally via `SharedPreferences`.
  - Toggle **Auto-start next session** on or off to automatically begin the next interval or wait for a manual tap.
- **Essential & Quick Controls:** Start, Pause, Resume, Reset, and Skip.
- **Background Foreground Service & Persistent Notification Controls:**
  - Runs the countdown inside an Android Foreground Service (`PomodoroTimerService`, `specialUse` type for API 34+) backed by monotonic `SystemClock.elapsedRealtime()` tracking so the timer remains accurate across app switches and screen lock.
  - Live persistent countdown notification in the notification shade with progress indicator and quick-action buttons to **Pause**, **Resume**, and **Skip**.
- **Session Completion Alerts:**
  - Separate high-priority `NotificationChannel` for session-complete alerts (distinct from the silent ongoing countdown channel).
  - Android 13+ (`POST_NOTIFICATIONS`) runtime permission handling without requesting unnecessary permissions.
- **Calm Daylight Minimalism UI:**
  - Soft Off-White (`#F8F9FA`) canvas, Pure White (`#FFFFFF`) elevated circular card & header pill, Deep Slate (`#1E293B`) primary text, Muted Slate (`#64748B`) secondary text, Calm Blue (`#3B82F6`) active ring & primary CTA, Soft Mist (`#E2E8F0`) ring track.
  - Tabular figures (`tnum`) so digits never jitter horizontally while counting down.
  - Responsive scrollable layouts with ≥ `48dp` touch targets and subtle `300ms` progress animation.

## Architecture
- `PomodoroApplication`: Registers notification channels and hosts the shared `PomodoroTimerEngine` singleton so timer state stays synchronized between the Foreground Service and UI.
- `model/PomodoroModels.kt`: Immutable `PomodoroUiState`, `TimerPhase` (`Work`, `ShortBreak`, `LongBreak`), `TimerStatus`, `TimerSettings`, and locale-aware time formatting.
- `data/TimerSettingsRepository.kt`: `TimerSettingsRepository` interface + `SharedPrefsTimerSettingsRepository` for lightweight local persistence.
- `engine/PomodoroTimerEngine.kt`: Pure-Kotlin countdown engine using monotonic elapsed time (`ElapsedTimeProvider`) for drift-free background timing, 4-session cycle tracking, auto-start handling, and skip/reset rules.
- `service/PomodoroTimerService.kt`: Android Foreground Service (`specialUse`) that keeps the process alive while ticking/paused, updates the ongoing notification reactively, and handles notification action intents (`Pause`, `Resume`, `Skip`).
- `notification/TimerNotificationManager.kt`: `TimerNotifier` interface + `AndroidTimerNotifier` managing both the silent ongoing countdown notification and high-priority completion alert channel.
- `viewmodel/PomodoroViewModel.kt`: Thin reactive bridge exposing `StateFlow<PomodoroUiState>` and forwarding user actions to `PomodoroTimerEngine`.
- `ui/PomodoroScreen.kt`, `ui/components/CircularTimerRing.kt`, `ui/components/TimerSettingsSheet.kt`: Stateless Composables with zero business logic inside UI functions.

## Opening & Running
1. Open this folder in **Android Studio** (Ladybug / Meerkat or newer with JDK 17 and Android SDK 35).
2. Let Android Studio sync Gradle automatically (uses Gradle `8.9` via `gradle/wrapper/gradle-wrapper.properties`).
3. Run unit tests (`app/src/test/java/com/pomodoro/focus/viewmodel/PomodoroViewModelTest.kt`) or deploy to a physical Android device (API 26+) to verify touch responsiveness, foreground service persistence on screen lock, and notification shade controls.
