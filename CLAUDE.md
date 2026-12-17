# CLAUDE.md — Hadir

Personal Android app that tracks my time inside / outside the office building, detects my STid badge events, warns me (lunch limit, missed badge, daily target) and produces evidence (PDF/CSV, comparison with the HR badge report).

**Read `docs/DAT.md` before any non-trivial change.** It is the source of truth for architecture, data model, rules and milestones. Design screens: https://claude.ai/artifact/YJjzTa2pjCUrqaG2eJj9sb

## Stack

Kotlin · Jetpack Compose (Material 3, custom theme) · MVVM + ui/domain/data layers · Hilt · Coroutines/Flow · Room · DataStore · Play Services Geofencing · NotificationListenerService · AlarmManager (exact) + WorkManager · Glance widgets · TileService · Open-Meteo (weather sky) · BiometricPrompt · Tink · Google Drive REST (`appDataFolder`).
minSdk 26, compile/target = latest stable. Gradle Kotlin DSL + `gradle/libs.versions.toml`.
Package: `ma.qallidi.hadir`.

## Commands

No Gradle wrapper is committed yet: CI installs Gradle 8.11.1 (`.github/workflows/android.yml`). Locally use Android Studio or an installed Gradle 8.11.1 (`gradle wrapper --gradle-version 8.11.1` creates `./gradlew`; commit it if you do).

```bash
gradle testDebugUnitTest           # JVM unit tests (domain) — run after every domain change
gradle assembleDebug               # debug APK → app/build/outputs/apk/debug/
gradle lint                        # must pass before a milestone is done
```

The APK for the phone comes from GitHub Actions: Actions tab → latest run → Artifacts → `hadir-debug-<run>`.

## Hard rules

1. **Observe only.** Never interact with badge readers, never emulate/replay/modify badges, never read STid's private data. STid is detected only through its notifications (and optionally UsageStats).
2. **Time:** store `Instant` (UTC millis). Day boundaries and display use `ZoneId.of("Africa/Casablanca")` via `java.time`. **Never hardcode an offset.** Inject `java.time.Clock`; no `System.currentTimeMillis()` / `Instant.now()` in domain code.
3. **Append-only evidence:** `raw_signal` rows are never updated or deleted. Manual changes to `presence_event` set `is_manual = true`, keep reason + note, and write a `presence_event_revision`.
4. **Domain is pure Kotlin** (`domain/`): no Android imports, fully unit-tested. Android APIs live in `signals/`, `alerts/`, `data/`, `widget/`, `tile/`, `ui/`.
5. **Privacy:** no analytics, no crash reporting SDKs, no network except Google Drive backup and Open-Meteo weather. `allowBackup="true"` limited by `data_extraction_rules.xml` to settings, profile photo and the database (the user asked to keep them across reinstalls). Never log personal data (locations, SSIDs, notification text) in release builds.
6. **Reliability:** every background registration (geofences, Wi-Fi callback, alarms) must be re-created on boot, app update and app start. Any new background feature gets a check in the daily health-check job.
7. **No new dependency** without adding it to the version catalog **and** to the DAT's "Technical choices" table with the reason.
8. Keep the DAT in sync: if you change architecture, the data model or a rule, update `docs/DAT.md` in the same change.

## Code conventions

- Kotlin official style (ktlint to be added in M8). Explicit types on public APIs. No `!!` (use `requireNotNull` with a message, or handle null).
- One screen = `XxxScreen` (stateless composable) + `XxxRoute` (collects state) + `XxxViewModel` exposing `StateFlow<XxxUiState>` and `fun onEvent(XxxEvent)`.
- Repositories return `Flow` for observed data, `suspend` for one-shot operations. Dispatchers are injected.
- Room: every schema change = new version + migration + migration test. Export schemas to `app/schemas/`.
- Strings in `strings.xml` (English first, French later) — no hardcoded UI text. Numbers/durations formatted through one `DurationFormatter` (`5h12`, `52 min`, `−0h14`).
- Theme tokens only from `ui/theme` (names match DAT §9: `bg, surface, card, ink, ink2, muted, line, border, track, inside, insideText, outside, outsideText, …`). No raw hex in screens.
- Both themes must work: check every new screen in dark and light. Touch targets ≥ 44 dp; content descriptions on icon-only buttons.
- Notifications: one channel per kind (tracking, transitions, lunch, target, missed badge, reports, backup) so the user can tune them.

## Testing

- New/changed domain logic ⇒ unit tests first. Use scenario fixtures (`app/src/test/resources/scenarios/*.json`) replayed with a fixed `Clock`.
- Must-cover cases: GPS flaps (< 3 min), badge without geofence, geofence without badge (missed-badge), Wi-Fi only, out-of-order signals, several exits per day, lunch outside the window, day crossing midnight, Ramadan target, offset change, leave/sick/holiday days.
- Don't mark a milestone done with failing tests or lint.

## How to work with me

- Work milestone by milestone (DAT §11). At the start of a milestone, post a short plan (files to create/change); then implement in small, compiling steps.
- Ask before: adding a permission, adding a dependency, changing the data model, or changing a business rule.
- When something depends on an open point (DAT §12: STid wording, HR report format, office coordinates/SSID, company rules), implement it **configurable with a clear TODO** instead of guessing.
- After each step: build, run unit tests, and tell me what to test on the phone (concrete steps).

## Open inputs (update when received)

- STid package: `com.stid.stidmobileid` — confirm on device.
- STid notification texts (success / failure / out of range): **TODO — screenshots pending.**
- Office location: set in the app (Settings → Workplace), never hard-coded.
- Office Wi-Fi SSID(s): **TODO.**
- HR report sample: **TODO.**
- Company rules (target, lunch window/limit, Ramadan hours): defaults in DAT §2.1 until confirmed.
