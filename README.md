# SleepPulse

A privacy-first, offline-capable Android sleep tracker and smart alarm inspired by Sleep Cycle, built natively with **Kotlin** and **Jetpack Compose (Material 3)**.

## Features

- **Smart Alarm:** Wakes you gently during your lightest sleep phase within a configurable wake-up window (Off / 15m / 30m / 45m) using `AlarmManager.setAlarmClock()`, gentle volume fade-in, vibration, and snooze.
- **Contactless Tracking:** Supports **Hybrid** (Accelerometer + Microphone), **Motion-only**, or **Microphone-only** tracking via a foreground service. Raw audio is analyzed strictly in memory and never uploaded or stored to disk.
- **Ambient Sleep-Aid Sounds:** Offline synthesized **White Noise**, **Brown Noise**, **Rain**, and **Ocean Waves** with volume control and automatic fade-out timer (`∞`, `15m`, `30m`, `45m`, `60m`).
- **Sleep Summary & Hypnogram:** Sleep Quality Score ring (`0–100`), stage breakdown (**Deep / Light / Awake**), custom Canvas hypnogram chart, and snore event counts.
- **Morning Mood & Lifestyle Tags:** Pre-sleep habit tagging, 5-level morning mood rating, notes, and tag-impact average score insights.
- **CSV & JSON Export:** Save directly to device storage (Storage Access Framework) or share via Android's share sheet (`FileProvider`). Includes an optional **Load Sample Week** button in the Journal tab to preview charts and exports immediately.

## Tech Stack

- **Language:** Kotlin 2.0
- **UI:** Jetpack Compose + Material 3 (Dark Midnight theme)
- **Persistence:** Room (SQLite) + Preferences DataStore
- **Background & Hardware:** ForegroundService (`microphone|specialUse`), `AudioRecord`, `SensorManager`, `AudioTrack`, `AlarmManager.setAlarmClock()`
- **Min / Target SDK:** Android 8.0 (API 26) / Android 15 (API 35)

## Build & Test

```bash
gradle testDebugUnitTest assembleDebug
```

The debug APK is generated at:
`app/build/outputs/apk/debug/app-debug.apk`

## Privacy

Zero network permissions are requested in the app. All sensor processing, sleep history, tags, and notes stay strictly on your device.
