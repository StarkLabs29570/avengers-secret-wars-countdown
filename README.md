# Avengers: Secret Wars – Countdown Widget

A minimal, cinematic native Android home-screen countdown widget tracking the time remaining until **Avengers: Secret Wars** (**17 December 2027, 12:00 AM IST / `Asia/Kolkata`**).

- **100% offline** — no internet, no login, no ads, no database, no tracking.
- **Native Android AppWidget** — place directly on your home screen, resize freely (`Compact`, `Standard`, `Expanded`).
- **Calendar-aware IST engine** — handles varying month lengths (28/29/30/31), leap years, and timezone/DST differences accurately.
- **Minimal glassmorphism design** — dark blurred user-supplied artwork, subtle red & blue edge lighting, single frosted rounded rectangle, crisp serif typography.
- **Zero negative values** — switches to **`THE WAIT IS OVER.`** when the target arrives.

## Preview

### Standard (4×2 — Primary Design)
![Standard Widget](screenshots/standard.png)

### Compact
![Compact Widget](screenshots/compact.png)

### Expanded
![Expanded Widget](screenshots/expanded.png)

### Arrival State
![Finished State](screenshots/finished.png)

## How to Install

1. Download the APK (`app-debug.apk` or `app-release.apk`) from the **Releases** page (or build it locally below).
2. Open the downloaded `.apk` file on your Android device (Android 8.0+ / tested targeting **Android 16, API 36**).
3. If prompted, allow installation from your browser or file manager.

## How to Add the Widget to Your Home Screen

**Option A (From your launcher):**
1. Long-press any empty space on your Android home screen.
2. Tap **Widgets**.
3. Scroll to **Avengers: Secret Wars**.
4. Drag the countdown widget onto your home screen and resize it if desired.

**Option B (From the companion app):**
1. Open **Secret Wars Countdown**.
2. Tap **Add Widget to Home Screen** (supported on most launchers).

## Update Behaviour & Android Limitations

Android restricts unrestricted per-second background redraws for home-screen widgets to protect battery life. Instead of running a battery-draining background service:
- The widget **updates automatically** at minute boundaries (and after reboot, app updates, or time/timezone changes).
- **Tap the widget** anytime for an immediate refresh to the exact current second.
- Opening the **companion app** shows a **live, second-by-second** ticking preview.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for details.

## Replacing the Background Image

The widget uses the local image stored at:

```
app/src/main/res/drawable-nodpi/secret_wars_bg.jpg
```

Swap that file with any image of your choice (keeping the filename `secret_wars_bg.jpg`) and rebuild.

## Building from Source

### Requirements
- JDK 17 or 21
- Android SDK with **Platform 36 (Android 16)** and **Build Tools 35.0.0**
- Gradle 8.8 (or Android Studio)

### Commands
```bash
# Run unit tests (timezone, leap years, month lengths, arrival state)
gradle testDebugUnitTest

# Build Debug & Release APKs
gradle assembleDebug assembleRelease
```

Outputs:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`

## Dependencies

Kept intentionally minimal:
- `androidx.core:core-ktx:1.13.1`
- `androidx.appcompat:appcompat:1.7.0`
- `androidx.annotation:annotation:1.8.2`
- `junit:junit:4.13.2` (unit tests only)

No networking libraries, no analytics, no ad SDKs, no Compose/Glance overhead.

## Project Structure

```text
avengers-secret-wars-countdown/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── java/com/secretwars/countdown/
│       │   │   ├── CountdownCalculator.kt
│       │   │   ├── WidgetRenderer.kt
│       │   │   ├── WidgetUpdateScheduler.kt
│       │   │   ├── SecretWarsWidgetProvider.kt
│       │   │   └── MainActivity.kt
│       │   ├── res/
│       │   └── AndroidManifest.xml
│       └── test/java/com/secretwars/countdown/
│           └── CountdownCalculatorTest.kt
├── docs/ARCHITECTURE.md
├── screenshots/
├── .github/workflows/build.yml
├── LICENSE
└── README.md
```

## License

Licensed under the [MIT License](LICENSE).
