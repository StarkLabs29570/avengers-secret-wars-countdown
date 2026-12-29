# Architecture & Android Widget Update Behaviour

## Component Overview

- **`CountdownCalculator.kt`**: Pure Kotlin calendar-aware engine using `java.time`. Normalizes all instants to `Asia/Kolkata` (IST, UTC+05:30), steps forward by whole calendar months without overshooting, then computes exact days, hours, minutes, and seconds. Never returns negative values. Returns `THE WAIT IS OVER.` once target arrival is reached.
- **`WidgetRenderer.kt`**: Renders the rounded dark widget frame, the user-supplied local artwork (`secret_wars_bg.jpg`) with `centerCrop` + StackBlur + readability scrim, subtle red/blue edge lighting, the single frosted rectangular glass panel with moderate corners, thin translucent white border, thin vertical column dividers, and bold white serif typography at the exact pixel size of the widget.
- **`SecretWarsWidgetProvider.kt`**: Native `AppWidgetProvider` that handles placement, resizing (`Compact` / `Standard` / `Expanded`), reboot (`BOOT_COMPLETED`), package updates (`MY_PACKAGE_REPLACED`), manual time/timezone/date changes, and immediate tap-to-refresh.
- **`WidgetUpdateScheduler.kt`**: Battery-efficient `AlarmManager` scheduler aligned to the next minute boundary (`:00`). Uses `setExactAndAllowWhileIdle` when permitted on Android 12+ and gracefully falls back to `setAndAllowWhileIdle` otherwise.
- **`MainActivity.kt`**: Minimal single-screen companion preview app that ticks live every second using the same `WidgetRenderer` and offers a one-tap **Add Widget to Home Screen** button (`AppWidgetManager.requestPinAppWidget`).

## Android Background Update Limitation

Android strictly restricts unrestricted background per-second execution for home-screen widgets (`AppWidgetProvider` / `RemoteViews`) to conserve battery. Running a persistent background service solely to redraw seconds every 1,000 ms is discouraged by the OS, increases battery drain, and is killed aggressively on Android 12–16.

To be reliable and battery-friendly:
1. **Home-screen widget**: Automatically refreshes at each minute boundary (when permitted by the OS) and on device wake/unlock/reboot/time changes, plus `updatePeriodMillis="1800000"` as a safety fallback.
2. **Instant exact seconds**: **Tap the widget** at any time to trigger an immediate redraw showing the exact second.
3. **Companion preview**: Opening the lightweight app displays a live, second-by-second ticking preview.

## Replacing the Background Artwork

Replace the file at:

```
app/src/main/res/drawable-nodpi/secret_wars_bg.jpg
```

Keep the same filename (or update `R.drawable.secret_wars_bg` in `WidgetRenderer.kt`), then rebuild the APK. No internet connection or server changes are required.
