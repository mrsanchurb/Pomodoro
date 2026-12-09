# Pomodoro Focus Timer — Android App Specification

## 1. Overview
This Android application helps users maintain deep focus using structured time intervals. It runs **25-minute work sessions** followed by **5-minute breaks**, built natively for Android with a calm, distraction-free interface.

---

## 2. Core Functionality
* **25-Minute Work Interval:** Counts down from `25:00` while the user focuses on a single task.
* **5-Minute Break Interval:** Automatically transitions to a `05:00` countdown once a work session finishes.
* **Essential Controls:** Allows users to **Start**, **Pause**, **Resume**, and **Reset** the active timer.
* **Phase Indicator:** Clearly displays whether the current session is a **Work** interval or a **Break**.
* **Completion Alert:** Triggers a local Android notification when a work or break period reaches zero.

---

## 3. Technical Architecture (Kotlin & Android)

### State Management
* Maintain a single, centralized UI state containing:
  * Current phase (`Work` or `Break`)
  * Remaining time in seconds
  * Timer status (`Idle`, `Running`, or `Paused`)
* Expose this state reactively so the UI updates smoothly every second without memory leaks.

### Countdown Engine (Kotlin Coroutines)
* Launch a coroutine loop tied to the lifecycle or ViewModel scope that ticks once every `1000ms` while active.
* Decrement the remaining time on each tick and emit the updated state.
* Cancel or pause the coroutine cleanly when the user taps **Pause** or **Reset**.
* Switch phases automatically (`Work` $\rightarrow$ `Break` or `Break` $\rightarrow$ `Work`) when the countdown hits `00:00`.

### Local Notifications
* Register a dedicated `NotificationChannel` on app startup for timer completion alerts.
* Handle runtime notification permissions (`POST_NOTIFICATIONS`) for Android 13 (API 33) and higher.
* Build and display a high-priority local notification when a 25-minute or 5-minute session completes, displaying a clear title (e.g., *"Work session complete"*) and body message.
* Configure a `PendingIntent` so tapping the notification returns the user directly to the active timer screen.

---

## 4. UI & Visual Design: Calm Daylight Minimalism

### Aesthetic Direction
A clean, airy, paper-like interface designed to minimize eye strain and eliminate visual clutter during daytime study or office sessions.

### Colour Palette
| Role | Colour Name | Hex Code | Usage |
| :--- | :--- | :--- | :--- |
| **Background** | Soft Off-White | `#F8F9FA` | Main screen canvas |
| **Surface / Card** | Pure White | `#FFFFFF` | Elevated containers and subtle cards |
| **Primary Text** | Deep Slate | `#1E293B` | Countdown digits, phase titles, primary labels |
| **Secondary Text** | Muted Slate | `#64748B` | Subtle hints, secondary labels, reset button |
| **Primary Accent** | Calm Blue | `#3B82F6` | Active progress ring, primary Start/Pause button |
| **Track / Divider** | Soft Mist | `#E2E8F0` | Inactive progress ring background track |

### Typography
* **Timer Digits:** Large, clean sans-serif font using **tabular figures (`tnum`)** so numbers (`25:00` $\rightarrow$ `24:59`) never jitter horizontally as they count down.
* **Phase Label:** Medium-weight, uppercase or tracked-out label (`FOCUS` / `BREAK`) positioned neatly above the timer digits.

### Screen Layout & Components
1. **Top Header:** Minimal phase indicator (`Work Session` or `Short Break`) centered at the top with generous whitespace.
2. **Center Visual Anchor:** A large, thin circular progress ring (`4dp`–`6dp` stroke width) centered on the screen. The ring smoothly depletes as seconds pass, housing the `25:00` countdown digits inside.
3. **Bottom Action Area:**
   * **Primary Action:** One solid, rounded-pill or soft-rectangle button (`Start` / `Pause`) styled in Calm Blue (`#3B82F6`) with white text.
   * **Secondary Action:** A subtle, low-emphasis text button (`Reset`) positioned directly beneath the primary button.