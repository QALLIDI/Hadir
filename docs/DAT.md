# DAT — Hadir (حاضر) · Android work-time tracker

**Document d'Architecture Technique** · v0.1 · 14 December 2026
Author: QALLIDI Mohammed Amine
Design reference: https://claude.ai/artifact/YJjzTa2pjCUrqaG2eJj9sb (11 screens, dark + light)

---

## 1. Context and goal

My employer records my working time through badge readers (STid Mobile ID on my phone). Lunch exits are tracked, and I need **my own, independent, trustworthy record** of when I am inside and outside the building, to:

- know in real time how long I have worked, how long my lunch lasts, and when my day is done;
- be warned before I exceed the lunch limit and when I forget to badge;
- produce evidence (PDF / CSV) and compare my log with the HR badge report.

The app **only observes**. It never communicates with badge readers, never modifies, replays or emulates badges, and never touches the STid app's data. It reads STid's *notifications* (with my explicit permission) and the phone's own signals.

### 1.1 Scope

| In scope (v1) | Out of scope |
|---|---|
| Android phone, single user (me) | iOS, multi-user, server/back-office |
| Automatic in/out detection (geofence, office Wi-Fi, STid notifications) | Any interaction with badge readers or the STid protocol |
| Live timers, lunch tracking, alerts | Payroll calculations |
| History, calendar, day types, balance, Ramadan schedule | Sharing data with the employer automatically |
| PDF/CSV export, HR report comparison | Play Store publication (sideloaded APK first) |
| Widgets, quick-settings tile, manual fixes | |
| Fingerprint lock, encrypted Google Drive backup | |

---

## 2. Functional overview (screens)

| Screen | Purpose | Entry point |
|---|---|---|
| **Today** | Live status (in/out), worked vs target ring, remaining time, "day done at", inside/outside/lunch tiles, timeline with STid badge times | Tab 1 |
| **Calendar** | Month grid with day types (worked, leave, sick, holiday), month/week balance, Ramadan schedule switch | Tab 2 |
| **History** | Week/month bars (inside + lunch), totals, vs target, avg lunch, avg arrival; links to Compare and Export | Tab 3 |
| **Settings** | Profile photo (local), theme (light/dark), workplace + geofence map, work rules, alert toggles; links to Detection and Privacy | Tab 4 |
| **Detection** | Enable/disable each signal (GPS geofence, office Wi-Fi, STid), missed-badge alert + delay, last event with signal agreement | Settings |
| **Compare with HR** | Import HR report (PDF/Excel/CSV), matching days, differences, missing records, export comparison | History |
| **Export evidence** | Period (day/week/month/custom), content checkboxes, PDF preview, export/share | History, Compare |
| **Privacy & backup** | Fingerprint lock, lock delay, Google Drive backup (encrypted), restore, export all (JSON), delete all | Settings |
| **Quick fix** | Quick-settings tile → bottom sheet to add a missed event (entered/left, time, reason, note) | QS tile, notification, timeline |
| **Widgets** | Large: status, worked/target, progress, lunch, done-at. Small: time left today; month balance | Home screen |
| **Notifications** | Ongoing tracking (chronometer), enter/exit, lunch −10 min / exceeded, daily target reached, missed badge, weekly/monthly report | System |

### 2.1 Business rules (configurable defaults)

| Rule | Default |
|---|---|
| Daily target | 8h00 (Mon–Fri) |
| Lunch limit | 60 min |
| Lunch detection | First OUT→IN interval ≥ 15 min that starts between 11:30 and 15:00 |
| Lunch warning | 10 min before the limit, then when exceeded |
| Missed-badge window | 2 min after a geofence/Wi-Fi transition (adjustable 1–10 min) |
| Geofence radius | 150 m (adjustable 100–300 m) |
| Ramadan schedule | Target 6h00, no lunch alert; dates pre-filled from the Hijri calendar, confirmed by the user |
| Weekly report | Saturday 09:00 |
| Monthly report | 1st of the month, 09:00 |
| Manual events | Always flagged `MANUAL`, with reason and note, shown as such in UI and exports |

---

## 3. Technical choices

| Concern | Choice | Why |
|---|---|---|
| Language | **Kotlin** | Native Android APIs needed (geofencing, notification listener, tiles, widgets) |
| UI | **Jetpack Compose + Material 3**, custom theme from the design | Matches the design and supports dark/light |
| Architecture | **MVVM + layered (ui / domain / data)**, unidirectional data flow, `StateFlow` | Testable, simple for one developer |
| DI | **Hilt** | Standard, works with WorkManager and services |
| Async | **Coroutines + Flow** | |
| Database | **Room** (SQLite) | Local only, relational, migrations |
| Preferences | **DataStore (Proto or Preferences)** | Settings, toggles, theme |
| Location | **Google Play Services Geofencing API** (ENTER / EXIT / DWELL) | Event-driven, battery-friendly, no continuous GPS |
| Wi-Fi | `ConnectivityManager.registerNetworkCallback(request, PendingIntent)` + `WifiInfo` via `NetworkCapabilities.transportInfo` | Survives process death; SSID/BSSID matching |
| STid detection | **`NotificationListenerService`** filtered on package `com.stid.stidmobileid` | STid posts a notification on badge (confirmed by user); exact wording TBD |
| Fallback detection | `UsageStatsManager` (STid app opened) | Backup signal if a notification is missed |
| Scheduling | **AlarmManager** exact alarms (`SCHEDULE_EXACT_ALARM`) for lunch/missed-badge; **WorkManager** for reports, backup, cleanup | Time-critical vs deferrable |
| Ongoing notification | Normal ongoing notification with `setUsesChronometer(true)` | Live timer without constant updates |
| Widgets | **Jetpack Glance** | Compose-like widgets |
| Quick tile | `TileService` | "Fix an event" |
| Biometrics | `androidx.biometric.BiometricPrompt` | Fingerprint app lock |
| Crypto | **Tink** (AES-256-GCM), key in **Android Keystore** | Encrypted backup |
| Backup | **Google Drive REST API v3, `appDataFolder`**, Google authorization via Credential Manager / `AuthorizationClient` | Private, hidden folder; only the app can read it |
| PDF export | `android.graphics.pdf.PdfDocument` | No dependency |
| HR import | CSV (built-in), Excel (lightweight XLSX reader, e.g. Apache POI *ooxml-lite* or FastExcel), PDF (PdfBox-Android text extraction) | Format of the HR report still unknown → pluggable importers |
| Fonts | Inter (text) + Space Grotesk (numbers/headings), bundled in `res/font` | Design fidelity, offline |
| Min / target SDK | **minSdk 26**, compile/target = latest stable at project creation | Modern APIs, covers my phone |
| Build | Gradle Kotlin DSL + **version catalog** (`libs.versions.toml`), latest stable versions at creation | |
| Distribution | Signed **sideloaded APK** (v1) | Notification access + background location are restricted on the Play Store |

---

## 4. Architecture

```mermaid
flowchart LR
  subgraph Signals["Signal sources (Android)"]
    GF[Geofence BroadcastReceiver]
    WF[Wi-Fi NetworkCallback PendingIntent]
    ST[STid NotificationListenerService]
    US[UsageStats: STid opened]
    MN[Manual: Quick fix / tile / notification action]
  end

  subgraph Domain["Domain (pure Kotlin)"]
    SR[SignalRecorder]
    FE[FusionEngine]
    DC[DayCalculator]
    AL[AlertPlanner]
    MB[MissedBadgeChecker]
    HM[HrMatcher]
  end

  subgraph Data["Data"]
    DB[(Room DB)]
    DS[(DataStore settings)]
  end

  subgraph Outputs
    UI[Compose UI]
    NT[Notifications]
    WG[Glance widgets + QS tile]
    EX[PDF / CSV / JSON export]
    BK[Encrypted Drive backup]
  end

  GF & WF & ST & US & MN --> SR --> DB
  DB --> FE --> DB
  FE --> AL --> NT
  FE --> MB --> NT
  DB --> DC --> UI & WG
  DS --> FE & DC & AL
  DB --> HM --> UI
  DB --> EX
  DB --> BK
```

### 4.1 Signal pipeline

1. Every source writes an immutable **`RawSignal`** (source, kind, timestamp, payload) — **never deleted, never edited**.
2. **`FusionEngine`** runs after each new signal and (re)builds **`PresenceEvent`s** (IN / OUT) for the affected day:
   - Transitions come from geofence and Wi-Fi; the **event time** is the STid badge time when one exists within ±5 min, otherwise the earliest of geofence/Wi-Fi.
   - Direction of an STid badge is inferred from presence state (outside → badge = IN; badge followed by exit within 5 min = OUT).
   - **Confidence** = number of agreeing sources (1–3) → "low / medium / high".
   - Debounce: ignore EXIT→ENTER flaps shorter than 3 min (GPS drift near the building).
3. **`AlertPlanner`** (re)schedules alarms from the current state: lunch −10 min, lunch exceeded, daily target reached.
4. **`MissedBadgeChecker`**: on a transition without STid badge, schedule a check at `t + window`; if still no badge → "No badge detected" notification with actions **Fix it** (opens Quick fix) / **I badged** (creates MANUAL badge).
5. **`DayCalculator`** derives per-day figures on read (inside time, outside time, lunch, balance) — not stored, except a cached `DaySummary` for widgets/history performance.

### 4.2 Time handling (important)

- Store every timestamp as **`Instant` (UTC epoch millis)**.
- Convert for display and day boundaries with **`ZoneId.of("Africa/Casablanca")`** through `java.time` and the device tzdata. **Never hardcode a UTC offset** — Morocco's offset changes around Ramadan.
- Inject a `Clock` everywhere (tests use a fixed clock).

---

## 5. Data model (Room)

```text
raw_signal
  id PK, source [GEOFENCE|WIFI|STID|APP_OPEN|MANUAL], kind [ENTER|EXIT|DWELL|CONNECT|DISCONNECT|BADGE|BADGE_FAILED|OPENED],
  at_utc, payload_json (e.g. SSID/BSSID, notification title/text, geofence accuracy), created_at

presence_event
  id PK, day (LocalDate), direction [IN|OUT], at_utc, badge_at_utc NULL,
  confidence [1..3], sources (bitmask), is_manual BOOL, manual_reason NULL, note NULL,
  created_at, updated_at

presence_event_revision          -- audit trail of every manual change
  id PK, event_id FK, old_json, new_json, changed_at, reason

day_type
  day PK (LocalDate), type [WORK|LEAVE|SICK|HOLIDAY|REMOTE|OFF], note NULL

holiday                          -- seeded from a bundled JSON, user-editable
  day PK, name, source [BUNDLED|USER]

ramadan_period
  year PK, start_day, end_day, target_minutes, confirmed BOOL

day_summary (cache)
  day PK, inside_min, outside_min, lunch_min NULL, target_min, balance_min, first_in_utc, last_out_utc, computed_at

hr_report
  id PK, period_start, period_end, file_name, format [CSV|XLSX|PDF], imported_at

hr_record
  id PK, report_id FK, day, in_time NULL, lunch_out NULL, lunch_in NULL, out_time NULL, raw_line
```

**Settings (DataStore):** workplace lat/lng/radius/label, office SSIDs + BSSIDs, STid package + match rules, daily target per weekday, lunch window/limit/warning, missed-badge window, alert toggles, theme (system/light/dark), background colour, report schedule, backup on/off + frequency + last backup, lock on/off + delay.

**Profile photo:** stored in app-private storage (`filesDir/profile.jpg`), never backed up unencrypted.

---

## 6. Android integration details

### 6.1 Permissions

| Permission | Used for | Asked when |
|---|---|---|
| `ACCESS_FINE_LOCATION` + `ACCESS_BACKGROUND_LOCATION` | Geofencing; reading Wi-Fi SSID | Onboarding (two steps: while-in-use, then "Allow all the time") |
| `POST_NOTIFICATIONS` | All alerts | Onboarding |
| Notification access (`BIND_NOTIFICATION_LISTENER_SERVICE`) | Reading STid notifications | Detection screen → system settings |
| Usage access (`PACKAGE_USAGE_STATS`) | Fallback: STid opened | Optional, Detection screen |
| `SCHEDULE_EXACT_ALARM` | Lunch and missed-badge alerts on time | Onboarding |
| `RECEIVE_BOOT_COMPLETED` | Re-register geofences/alarms after reboot | Manifest only |
| `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE` | Wi-Fi detection | Manifest only |
| `USE_BIOMETRIC` | App lock | Manifest only |
| `INTERNET` | Google Drive backup only | Manifest only |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Reliable background events | Onboarding (sideloaded app) |

### 6.2 Reliability

- Re-register geofences and the Wi-Fi callback on: boot, app update (`MY_PACKAGE_REPLACED`), location settings change, and app start.
- Onboarding checklist screen showing each requirement's status (location always, notifications, notification access, exact alarms, battery optimisation off, OEM autostart where applicable — see dontkillmyapp.com for the phone brand).
- A daily WorkManager "health check" verifies permissions are still granted and warns if not.

### 6.3 STid notification parsing

- Listen only to `com.stid.stidmobileid` (confirm the package name on the phone).
- Store title, text, `postTime` in `raw_signal.payload_json` for every STid notification (for debugging and evidence).
- Classify with **configurable regex rules** (success / failure / other). **TODO: fill from the real screenshots** (successful badge, failed / out-of-range badge).
- Use `StatusBarNotification.postTime` as the badge time.

### 6.4 HR report import

- Importer interface `HrReportImporter { fun canRead(uri): Boolean; fun read(uri): List<HrRecord> }` with CSV, XLSX and PDF implementations.
- First import of a new format shows a **column-mapping step** (date, in, lunch out, lunch in, out); the mapping is saved.
- `HrMatcher` compares per day with a tolerance (default 2 min) and outputs: MATCH, DIFF (with minutes), MISSING_IN_HR, MISSING_IN_APP.
- **TODO: get a real HR report sample to finalise the parsers.**

### 6.5 Exports

- **PDF:** A4, header (name, period, generated at), one row per day (in, lunch, out, inside total, sources, manual flag), totals, optional comparison section, footer "Generated by Hadir — personal record".
- **CSV:** one row per presence event + one per day summary.
- **JSON:** full database dump (for personal archive / migration).
- Shared through `FileProvider` + Android share sheet.

### 6.6 Backup

- Daily WorkManager job (charging + unmetered network preferred): serialise DB → JSON → compress → **encrypt with Tink AEAD** (key in Android Keystore, wrapped key + passphrase-derived key so restore works on a new phone) → upload to Drive `appDataFolder`, keep last 7 copies.
- Restore: list backups, download, decrypt (ask passphrase), replace DB after confirmation.

---

## 7. Security and privacy

- **No backend, no analytics, no ads, no third-party SDKs that send data.** Network is used only for Google Drive backup.
- Database stays in app-private storage; `android:allowBackup="false"` (our own encrypted backup replaces Android auto-backup).
- Fingerprint lock (`BiometricPrompt`, device credential fallback), relock after the configured delay in background; `FLAG_SECURE` on screens with personal data is optional (screenshots are useful as evidence — default **off**).
- Raw signals and manual-edit history are append-only, so the log stays credible.
- "Delete all data" wipes DB, DataStore, files and (optionally) Drive backups after double confirmation.

---

## 8. Project structure

```text
hadir/
├─ app/
│  └─ src/main/java/ma/qallidi/hadir/
│     ├─ HadirApp.kt                 (Hilt application)
│     ├─ di/                            (Hilt modules)
│     ├─ data/
│     │  ├─ db/                         (Room DB, DAOs, entities, migrations)
│     │  ├─ prefs/                      (DataStore)
│     │  ├─ repository/
│     │  └─ backup/                     (Drive client, crypto, serializer)
│     ├─ domain/
│     │  ├─ model/
│     │  ├─ engine/                     (FusionEngine, DayCalculator, AlertPlanner, MissedBadgeChecker)
│     │  ├─ hr/                         (importers, HrMatcher)
│     │  └─ calendar/                   (day types, holidays, Ramadan)
│     ├─ signals/
│     │  ├─ geofence/                   (registrar, receiver)
│     │  ├─ wifi/                       (callback registrar, receiver)
│     │  ├─ stid/                       (NotificationListenerService, classifier)
│     │  └─ usage/
│     ├─ alerts/                        (channels, NotificationFactory, AlarmScheduler, receivers, actions)
│     ├─ export/                        (PdfExporter, CsvExporter, JsonExporter)
│     ├─ widget/                        (Glance widgets + receivers)
│     ├─ tile/                          (FixEventTileService)
│     ├─ security/                      (BiometricGate, Keystore)
│     └─ ui/
│        ├─ theme/                      (colors, type, shapes — tokens below)
│        ├─ components/
│        ├─ navigation/
│        └─ screens/ today, calendar, history, settings, detection, compare, export, privacy, quickfix, onboarding
│  └─ src/test/        (domain unit tests — JVM)
│  └─ src/androidTest/ (Room, receivers, UI tests)
├─ docs/  DAT.md
├─ gradle/libs.versions.toml
└─ CLAUDE.md
```

---

## 9. Design tokens

| Token | Dark | Light |
|---|---|---|
| background | `#0B1A2E` (alt: `#0E1116`, `#0F1F1A`, `#1A1428`) | `#F3F5F9` |
| surface | `#171B22` | `#FFFFFF` |
| card (notifications/sheets) | `#1C2230` | `#FFFFFF` |
| ink / ink2 | `#F2F4F7` / `#C9CFD9` | `#0F172A` / `#334155` |
| muted / muted2 | `#9AA3B2` / `#B5BDCB` | `#5B6475` / `#475467` |
| line / border | `#232934` / `#2E3542` | `#E6EAF0` / `#D5DBE4` |
| track | `#2B3240` | `#E3E7EE` |
| **inside (accent blue)** fill / text | `#5B9BFF` / `#8DB8FF` | `#5B9BFF` / `#1D5FD6` |
| **outside (orange)** fill / text | `#FF9F43` / `#FFB46B` | `#FF9F43` / `#B45309` |
| inside container bg / border / text | `#13233F` / `#23406F` / `#A9BCDB` | `#E8F0FF` / `#BCD3FB` / `#3B5A8C` |
| outside container bg / border / text | `#33220F` / `#6B4413` / `#E0BE96` | `#FFF1E2` / `#F3C98F` / `#8A4B0F` |
| leave / sick / holiday | `#B9A4FA` / `#F59AC0` / `#6FD3A6` | same |
| danger | `#F06B6B` | `#C62828` |

Typography: **Space Grotesk** (headings 28/700, numbers 18–44/600–700), **Inter** (body 14/400, labels 12–13). Radius: cards 16–20, buttons 14, chips 999. Touch targets ≥ 44 dp. Icons: outline, 2 px stroke (Material Symbols Outlined or Lucide-style vectors).

---

## 10. Testing strategy

- **Domain (JVM, highest priority):** FusionEngine (flaps, missing badge, badge without geofence, Wi-Fi only, out-of-order signals), DayCalculator (lunch detection, multiple exits, midnight, DST/Ramadan offset change, day types, Ramadan target), HrMatcher (tolerance, missing days), AlertPlanner.
- Scenario fixtures as JSON timelines (`test/resources/scenarios/*.json`) replayed with a fixed `Clock`.
- **Instrumented:** Room migrations, notification listener classification, geofence receiver.
- **Manual field test checklist:** a full office day (arrival, lunch, departure), phone reboot, airplane mode, battery saver, Wi-Fi off.

---

## 11. Delivery plan (milestones)

| # | Milestone | Content |
|---|---|---|
| M1 | Skeleton | Project, Hilt, Room, DataStore, theme (dark/light), navigation, Today screen with **manual** events, DayCalculator + tests |
| M2 | Geofence + alerts | Onboarding/permissions, workplace setup (use my location / map pin / radius), geofencing, ongoing notification, enter/exit + lunch + target alerts — **done in code** (map pin replaced by pasted coordinates / Maps link until M8) |
| M3 | Badge + Wi-Fi | STid notification listener + classifier, Wi-Fi detection, FusionEngine, Detection screen, missed-badge alert, Quick fix sheet + QS tile — **listener, classifier (configurable words + live log in Settings), Wi-Fi and releases done; QS tile and notification actions moved to M6** |
| M4 | History & calendar | History (week/month), Calendar, day types, holidays, Ramadan schedule, balances — **done in code** (Moroccan holidays built in, Islamic dates from Umm al-Qura with a ±day shift) |
| M5 | Evidence | PDF/CSV export, HR import + column mapping + Compare screen — **done in code** (HR import: CSV + Excel; PDF import waits for a real report) |
| M6 | Final design + widgets | Full visual design from the canvas: animated weather skies (Open-Meteo), Urbanist/Inter fonts, profile photo, theme switch (system/light/dark); Glance widgets (large, time left, balance); QS tile + notification actions ("I badged", "Fix it") — **done in code** |
| M7 | Privacy & backup | Biometric lock, encrypted Drive backup/restore, export all, delete all |
| M8 | Polish | Field testing, battery tuning, French strings, accessibility pass |

---

## 12. Open points

| # | Question | Owner | Status |
|---|---|---|---|
| 1 | Exact STid notification wording (success, failure, out of range) | Me — screenshots | Pending (15 Dec) |
| 2 | Confirm STid package name on my phone | Me | Pending |
| 3 | Office coordinates + entrance used for badging | Me — at the office | Pending |
| 4 | Office Wi-Fi SSID(s) | Me | Pending |
| 5 | HR badge report sample (format, columns) | Me — from HR | Pending |
| 6 | Real company rules: daily target, lunch window/limit, Ramadan hours | Me | Pending |
| 7 | Phone model / Android version / OEM battery restrictions | Me | Pending |
| 8 | App languages (English first; French? Arabic?) | Me | To decide |

---

## 13. Risks

| Risk | Mitigation |
|---|---|
| OEM kills background components → missed events | Battery-optimisation exemption, OEM autostart guide, health-check job, missed-badge alert, manual fix |
| STid changes its notification text or stops posting one | Configurable regex rules, raw notifications stored, UsageStats fallback, missed-badge alert |
| GPS drift near the building → false exits | Wi-Fi confirmation, DWELL, 3-min debounce, radius tuning |
| HR report format changes | Pluggable importers + saved column mapping |
| Data loss (phone lost/changed) | Encrypted daily Drive backup, JSON export |
| Credibility of a self-made log | Append-only raw signals, audit trail for manual edits, multi-source confidence shown in exports |


## Addendum — badge detection (Dec 2026)

Field test: STid Mobile ID gives **no notification** when badging, only a vibration. Its only notification is a permanent, untitled "Bluetooth enabled" one shown when the STid app is opened; it is ignored by default (ignore permanent notifications = on). The notification listener stays as a
backup, but the main badge signal is now **Bluetooth proximity to the office STid reader** (Architect Blue readers
advertise over BLE). The user saves the reader once (Find my reader); a hardware-filtered background scan delivers
sightings to `ReaderReceiver`; `ReaderProximity` (pure, tested) emits one badge per approach (strong signal after being
away ≥ 45 s, ≥ 90 s between badges). A reader badge only confirms the last un-badged event within the merge window,
including a GPS/Wi-Fi event that arrives up to 5 min later; it never creates or flips an event. Payload `{"via":"reader"}`.

**Update (16 Dec):** a successful badge shows an in-app panel in STid: "Successful identification : ATTIJARIWAFAv1"
(no system notification). Hadir now reads that line with an accessibility service limited to STid's package
(`StidScreenService`, `StidScreenMatcher`, tested): one badge per panel, duplicates within 20 s ignored; the card number
on the screen is never stored. This is the primary badge signal; the Bluetooth reader stays as an optional backup.

**Update (17 Dec):** a reader badge now records the entry/exit by itself, like any STid badge (fusion: attach to an
un-badged event within 5 min, otherwise switch inside/outside). GPS/Wi-Fi are no longer needed to approve it.

**Update (17 Dec, field test):** the reader is visible (`ARCblue`, about −62 dBm at the door). STid notifications are
never badges, so the notification listener is no longer registered (no failure words, no package field, no Setup step).
Badges come from the reader and from the "Successful identification" screen.

**Update (17 Dec): keeping settings across reinstall.** Updates keep all data as long as every APK is signed with the
same key (GitHub secrets). For uninstall/reinstall: (1) `SettingsBackup` writes Downloads/Hadir/hadir-settings.json after
every settings change (all DataStore keys, type-tagged JSON) and Settings › Backup can save/restore it via the system file
picker; (2) `allowBackup` is now on, limited by `data_extraction_rules.xml` to settings, profile photo and the database
(Google backup is end-to-end encrypted with the screen lock).

**Update (17 Dec): exact positions.** The user saves three spots (STid reader, desk, company door after the reader) with
"I'm here" (best of 4 fixes). Saving the desk re-centres the office geofence on it. ~45 s after every badge an exact alarm
runs `PositionChecker`: one high-accuracy fix, `OfficePositions.direction` (pure, tested): nearer the desk by a clear
margin = IN, nearer the door = OUT, otherwise unknown. `applyPositionDirection` then confirms the badge's event, corrects its
direction, or deletes it as a walk-past (same side as before), each with an audit revision; events also backed by GPS/Wi-Fi
are never overruled. Desk and door are 20–50 m apart, close to indoor GPS error, so unclear fixes change nothing.

**Update (17 Dec): responsive pass (Honor X8a, Android 14, ~392 dp, large system font).** `ScreenSpec` (width + font scale →
compact gutters/spacing), `FitText` (one line, shrinks instead of wrapping) for every number and tile label, Today ring sized
from the screen width, ellipsis on timeline/status texts, keyboard-aware screens (`imePadding`), tighter nav pill when compact.

**Update (17 Dec): logo.** The chosen logo is now **Logo F "Clock check"**: white clock ring with 12 ticks and a check
mark on a blue → violet → pink gradient (#4C6FFF → #8F7BFF → #F29BD4). Launcher icon (adaptive, with monochrome for themed
icons) and the status-bar icon use it.
