# CLAUDE.md — Hadir

Personal Android app that tracks my time inside / outside the office building, detects my STid badge events, warns me (lunch limit, missed badge, daily target) and produces evidence (PDF/CSV, comparison with the HR badge report).

**Read `docs/DAT.md` before any non-trivial change.** It is the source of truth for architecture, data model, rules and milestones. Design screens: https://claude.ai/artifact/YJjzTa2pjCUrqaG2eJj9sb — **the "Hadir v2" section (EN / FR / AR) is the target**; older artboards are history.

## Stack

Kotlin · Jetpack Compose (Material 3, custom theme) · MVVM + ui/domain/data layers · Hilt · Coroutines/Flow · Room · DataStore · Play Services Geofencing · BLE reader scan · AccessibilityService (STid screen only) · AlarmManager (exact) + WorkManager · Glance widgets · TileService · Open-Meteo (weather). Fonts: Urbanist + Inter, Cairo for Arabic.
minSdk 26, compile/target 35 (AGP 8.7.3, Kotlin 2.1.0). Gradle Kotlin DSL + `gradle/libs.versions.toml`.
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

1. **Observe only.** Never interact with badge readers, never emulate/replay/modify badges, never read STid's private data. STid is detected only by reading its "Successful identification" screen (accessibility, STid package only) and by seeing the reader over Bluetooth. The card number on STid's screen is never stored.
2. **Time:** store `Instant` (UTC millis). Day boundaries and display use `ZoneId.of("Africa/Casablanca")` via `java.time`. **Never hardcode an offset.** Inject `java.time.Clock`; no `System.currentTimeMillis()` / `Instant.now()` in domain code.
3. **Append-only evidence:** `raw_signal` rows are never updated or deleted. Turning a move round adds MANUAL to its sources; a move with `STID` is never removed by hand. Manual changes to `presence_event` set `is_manual = true`, keep reason + note, and write a `presence_event_revision`.
4. **Domain is pure Kotlin** (`domain/`): no Android imports, fully unit-tested. Android APIs live in `signals/`, `alerts/`, `data/`, `widget/`, `tile/`, `ui/`.
5. **Privacy:** no analytics, no crash reporting SDKs, no network except Open-Meteo weather (backup goes through Android's own backup). `allowBackup="true"` limited by `data_extraction_rules.xml` to settings, profile photo and the database (the user asked to keep them across reinstalls). Never log personal data (locations, SSIDs, notification text) in release builds.
6. **Reliability:** every background registration (geofences, Wi-Fi callback, alarms) must be re-created on boot, app update and app start. Any new background feature gets a check in the daily health-check job.
7. **No new dependency** without adding it to the version catalog **and** to the DAT's "Technical choices" table with the reason.
8. Keep the DAT in sync: if you change architecture, the data model or a rule, update `docs/DAT.md` in the same change.
9. **STid's success screen is the real time** (V2.10). While that screen is read, the reader over Bluetooth never makes a move by itself (V2.10.1); only when STid reading is off does it, shown as "badge not confirmed". GPS, Wi-Fi and the position check only detect an entry or exit; when a badge joins a detected-only event (within `badgeConfirmWindow`), the event takes the badge time. A detected-only event is always shown as "Detected · not a badge".
10. **Finish the day** ends a day before the target once outside (`ended_days` → `WorkRules.dayEnded`); any new entry reopens it. Outside for 30 min with no new entry, the day closes by itself (`WorkRules.autoEndAfter`, derived, never stored) and Resume is hidden. Once the day is `over`, Hadir is silent and ignores STid's screen (never `disableSelf()`: only the user could undo it); a day closed by a long break is not over.
11. **Gamification never rewards overtime or manual events.** Game values (XP, levels, streaks, trophies) are derived by the pure `GameEngine` from events and day plans; never stored, never editable (DAT §2.4).
12. **Three languages, RTL.** EN / FR / AR from the Kotlin tables in `i18n/` (`Strings` + `StringsEn/Fr/Ar`); add a text = add a member and its three translations. Use `start`/`end`, never `left`/`right`; Western digits and 24 h everywhere; Moroccan Arabic month names; Arabic plurals through `Formats.arCount`. Wording comes from the canvas microcopy table.

## Code conventions

- Kotlin official style (ktlint to be added in M8). Explicit types on public APIs. No `!!` (use `requireNotNull` with a message, or handle null).
- One screen = `XxxScreen` (stateless composable) + `XxxRoute` (collects state) + `XxxViewModel` exposing `StateFlow<XxxUiState>` and `fun onEvent(XxxEvent)`.
- Repositories return `Flow` for observed data, `suspend` for one-shot operations. Dispatchers are injected.
- Room: every schema change = new version + migration + migration test. Export schemas to `app/schemas/`.
- Strings in the `i18n/` Kotlin tables for EN, FR and AR — no hardcoded UI text. Numbers/durations formatted through `Formats` (`5h12` in EN/FR, `5:12` in AR, `52 min`, `−0h14`).
- Theme tokens only from `ui/theme` (v2 names, DAT §9: `bg, surface, surface2, line, ink, ink2, muted, gold, goldInk, goldTint, goldLight, coral, coralFill, coralTint`). No raw hex in screens.
- v2 is dark first; light keeps the v1 tokens until a v2 light palette exists. Check every screen in EN, FR and AR (RTL). Touch targets ≥ 44 dp; content descriptions on icon-only buttons.
- Notifications: one channel per kind (tracking, transitions, lunch, target, missed badge, reports, backup) so the user can tune them.

## Testing

- New/changed domain logic ⇒ unit tests first. Use scenario fixtures (`app/src/test/resources/scenarios/*.json`) replayed with a fixed `Clock`.
- Must-cover cases: badge moves a detected event to the badge time, GPS entry long before the badge, Finish the day / reopen, game goals/XP/streaks/levels, GPS flaps (< 3 min), badge without geofence, geofence without badge (missed-badge), Wi-Fi only, out-of-order signals, several exits per day, lunch outside the window, day crossing midnight, Ramadan target, offset change, leave/sick/holiday days.
- Don't mark a milestone done with failing tests or lint.

## How to work with me

- Work milestone by milestone (DAT §14, V2.0 → V2.5). At the start of a milestone, post a short plan (files to create/change); then implement in small, compiling steps.
- Ask before: adding a permission, adding a dependency, changing the data model, or changing a business rule.
- When something depends on an open point (DAT §12: lunch limit, Arabic review, HR report format), implement it **configurable with a clear TODO** instead of guessing.
- After each step: build, run unit tests, and tell me what to test on the phone (concrete steps).

## Open inputs (update when received)

- STid package: `com.stid.stidmobileid` (confirmed). STid gives no badge notification; success screen reads "Successful identification : ATTIJARIWAFAv1".
- Office reader: `ARCblue`, about −62 dBm at the door; reader, desk and door positions are saved in the app.
- Office location / Wi-Fi: set in the app, never hard-coded.
- Lunch limit: **30 min** when I take a break, usually 12:00–12:30. **A break is optional** (23/12): no lunch goal, XP, streak or trophy, and "done at" never adds one in advance.
- HR report sample: **TODO** (PDF import).
- Arabic strings: **native review before release.**

## Integrity & reliability (v2.6)
- Raw signals are hash-chained: every insert stores `prevHash` + SHA-256 `hash` (`IntegrityChain`). Never backfill or edit old rows; a broken chain is the point — the export states "integrity verified / broken". DB is v3; keep `MIGRATION_2_3`.
- `last_signal_at` lives in DataStore but is deliberately NOT part of `AppSettings`, so stamping it on every signal never churns the settings flow or the auto-backup.
- Detection Health logic is pure (`DetectionHealth`); the Android side only gathers flags (`Permissions`, battery, last signal). Add new checks to the pure analyzer with a test.
- App lock uses `BiometricPrompt`, so `MainActivity` is a `FragmentActivity`. If no device lock is set up, never trap the user (unlock automatically).

## Real badge = STid only (v2.6.5)
- A move is a REAL badge only when STid saw it: `SignalSource.STID in sources` (`PresenceEvent.realBadge`), and since V2.10 only its success screen gives `STID`; the reader gives `READER`. The reader, GPS, Wi-Fi and a manual "I badged" never make a real badge. The "Badge · heure réelle" label, the all-badged / on-time goals and `firstInBadged` all use `realBadge`.
- `badgeAt` is set only by STid's success screen. `confirmBadge` ("I badged" on the alert) must NOT set `badgeAt`; it only adds MANUAL, which marks the event `acknowledged` (silences the missed-badge alert) without faking a badge.
- `acknowledged` = realBadge OR READER OR manual OR MANUAL in sources. Use it (not `badgeAt`) for: suppressing the missed-badge alert, the flap/lingering rules. After a confirmed/acknowledged exit, a GPS/Wi-Fi re-entry within `lingerWindow` (10 min) is drift and is ignored.
- Late signals: GPS can deliver a transition after a newer event. A detection older than the last event never adds or cancels a move (it may add its source to the same move). `FusionEngine.redundant` finds phantom repeats already stored; they are removed with an audit revision, raw signals kept.
- Restore (`HistoryBackup`) is the only code allowed to clear and refill `raw_signal`: saved rows go back unchanged, newer local ones are re-chained after them, in one transaction. A new table or column must be added to `HistoryBackup` too.
- The reader and STid's screen can both see one badge: within 120 s they are the same badge (`DoubleBadge.WINDOW`, `FusionEngine`), at the screen's time. Never record both as moves.
