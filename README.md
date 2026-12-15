# Hadir · حاضر

Personal Android app that tracks time inside and outside the office building, detects STid badge events and keeps an independent, trustworthy work-time log.

- Architecture and plan: [`docs/DAT.md`](docs/DAT.md)
- Rules for coding with Claude Code: [`CLAUDE.md`](CLAUDE.md)

## Get the APK

Every push to `main` runs **GitHub Actions → Android APK**:

1. Unit tests of the domain engine (`testDebugUnitTest`).
2. Debug APK build (`assembleDebug`).

Open the run in the **Actions** tab, scroll to **Artifacts** and download `hadir-debug-<run>`. Unzip it and install `app-debug.apk` on your phone (allow "install unknown apps" for your browser or file manager).

## Status

**M2 – real detection and alerts** (this commit)

- Settings tab: setup checklist (location, "all the time", notifications, exact alarms, battery), office zone from your current location or pasted coordinates / Maps link, radius 100–300 m, work rules, alert switches.
- Office geofence (Google Play services), restored after reboot and app update.
- Ongoing notification with a live inside/outside timer; enter/leave notifications.
- Alerts: lunch ends in 10 min, lunch limit passed, daily target reached, missed badge. Each alarm re-checks your log before it fires, so a stale alert never shows.
- Today shows a "Finish setup" banner until the office is set and permissions are granted.
- Domain: `AlertPlanner` (when alerts fire) with unit tests, next to `FusionEngine` and `DayCalculator`.

**M1 – skeleton**: project, domain engine, Today screen, manual events, debug **Test signals** buttons (still there; STid and Wi-Fi detection arrive in M3).

### Try M2 on the phone

1. Install the APK, open **Settings** and tap **Allow** on each step. For "Location all the time" choose **Allow all the time**.
2. At the office entrance, tap **Use my current location** (or paste coordinates). Keep 150 m unless exits are missed.
3. Walk out and back in: the notification timer switches between *Inside* and *Outside* within a minute or two (geofences are not instant).
4. On Xiaomi/Oppo/Samsung, also allow autostart / no battery restriction for Hadir if the timer stops updating.

## Build locally (optional)

Open the folder in Android Studio (it creates the Gradle wrapper), or with Gradle 8.11.1 installed:

```bash
gradle testDebugUnitTest assembleDebug
```
