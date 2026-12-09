# Pomodoro Focus Timer (Android)

A native Android Pomodoro focus timer built with **Kotlin**, **Jetpack Compose**, and **Kotlin Coroutines**, following the **Calm Daylight Minimalism** specification in `description.md` and the engineering guidelines in `avoid.md`.

## Features
- **25-Minute Work Sessions** (`25:00`) and **5-Minute Short Breaks** (`05:00`)
- **Automatic Phase Transitions** (`Work` → `Break` → `Work`) when the countdown hits `00:00`
- **Essential Controls:** Start, Pause, Resume, and Reset
- **Calm Daylight Minimalism UI:**
  - Soft Off-White (`#F8F9FA`) canvas, Pure White (`#FFFFFF`) elevated circular card & header pill, Deep Slate (`#1E293B`) primary text, Muted Slate (`#64748B`) secondary text, Calm Blue (`#3B82F6`) active ring & primary CTA, Soft Mist (`#E2E8F0`) ring track
  - Tabular figures (`tnum`) so digits never jitter horizontally while counting down
  - Responsive scrollable layout with ≥ `48dp` touch targets and subtle `300ms` progress animation
- **Local Completion Notifications:**
  - Dedicated high-priority `NotificationChannel` created on app startup
  - Android 13+ (`POST_NOTIFICATIONS`) runtime permission handling without requesting unnecessary permissions
  - `PendingIntent` with `singleTop` launch mode to return directly to the active timer screen

## Architecture
- `PomodoroApplication`: Registers the local notification channel at startup.
- `model/PomodoroModels.kt`: Immutable `PomodoroUiState`, `TimerPhase`, `TimerStatus`, and locale-aware integer-second time formatting.
- `viewmodel/PomodoroViewModel.kt`: Centralized `StateFlow<PomodoroUiState>` surviving configuration changes, with a coroutine countdown loop on `viewModelScope`.
- `notification/TimerNotificationManager.kt`: `TimerNotifier` interface + `AndroidTimerNotifier` using `applicationContext` to prevent memory leaks.
- `ui/PomodoroScreen.kt` & `ui/components/CircularTimerRing.kt`: Stateless Composables with cached `Stroke` objects (`remember`) and zero business logic inside UI functions.

## Opening & Running
1. Open this folder in **Android Studio** (Ladybug / Meerkat or newer with JDK 17 and Android SDK 35).
2. Let Android Studio sync Gradle automatically (uses Gradle `8.9` via `gradle/wrapper/gradle-wrapper.properties`).
3. Run unit tests (`app/src/test/java/com/pomodoro/focus/viewmodel/PomodoroViewModelTest.kt`) or deploy to a physical Android device (API 26+) to verify touch responsiveness, rotation handling, and real notification alerts.
