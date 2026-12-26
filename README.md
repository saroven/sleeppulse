# SleepPulse

A privacy-first, offline-capable Android sleep tracker and smart alarm inspired by Sleep Cycle, built natively with **Kotlin** and **Jetpack Compose (Material 3)**.

## Features

- **Smart Alarm:** Wakes you gently during your lightest sleep phase within a configurable wake-up window (Off / 15m / 30m / 45m) using `AlarmManager.setAlarmClock()`, gentle volume fade-in, vibration, and snooze.
- **Contactless Tracking:** Supports **Hybrid** (Accelerometer + Microphone), **Motion-only**, or **Microphone-only** tracking via a foreground service.
- **Snore & Sleep-Talk Clip Recording:** Automatically captures short local WAV clips (with pre-roll audio) on loud snore or vocal events, pauses during ambient sound playback to avoid false triggers, and includes an in-app player, filter chips (**All / Snore / Sleep Talk**), sensitivity selector, sharing, and automatic retention cleanup (`7d / 14d / 30d`).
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

### Signing & In-Place Updates

GitHub Actions signs every build with a **permanent project keystore** stored in repository secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) and auto-increments `versionCode` using `100 + GITHUB_RUN_NUMBER`. This prevents Android's `"package conflicts with an existing package"` error so future releases update cleanly in place while preserving your sleep history and audio clips.

## Privacy

Zero network permissions are requested in the app. All sensor processing, sleep history, tags, and notes stay strictly on your device.
