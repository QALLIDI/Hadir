# DAT — Hadir (حاضر) · Android work-time tracker

**Document d'Architecture Technique** · **v2.0** · 19 December 2026
Author: QALLIDI Mohammed Amine
Design reference: https://claude.ai/artifact/YJjzTa2pjCUrqaG2eJj9sb. The **"Hadir v2"** section is the target: 12 screens + 3 "Finish the day" states, each in EN / FR / AR, dark. Above it, the v1 screens are history.

> **v2 in one paragraph.** Hadir v1 (M1–M6) works on the phone. v2 does not change how presence is detected. It changes:
> - **the look:** a new design system in gold, coral and ink;
> - **navigation:** 5 tabs, with a new **Progress** tab;
> - **gamification:** points, levels, streaks, daily goals and trophies, computed, never edited by hand;
> - **languages:** English, French and Arabic, with full right-to-left layout;
> - **two business rules:** **the reader badge is the real time**, and **Finish the day** ends a day before the target.
>
> Sections marked **(v2)** are new or changed. §14 lists the v2 work in order.

---

## 1. Context and goal

My employer records my working time through STid badge readers (STid Mobile ID on my phone), lunch exits included. I need **my own, independent, trustworthy record** of when I am inside and outside the building, to:

- know in real time how long I have worked, how long my lunch lasts, and when my day is done;
- be warned before I exceed the lunch limit and when I forget to badge;
- produce evidence (PDF / CSV) and compare my log with the HR badge report;
- **(v2)** stay motivated to be on time and badge every move, without rewarding overtime.

The app **only observes**:
- it never sends anything to a reader, and never modifies, replays or emulates a badge;
- it never touches STid's data;
- it reads STid's success screen (accessibility, STid only) and the phone's own signals (Bluetooth, GPS, Wi-Fi).

### 1.1 Scope

| In scope | Out of scope |
|---|---|
| Android phone, single user (me), sideloaded APK | iOS, multi-user, server, Play Store |
| Automatic entry/exit: reader badge, STid success screen, geofence, office Wi-Fi, position check | Any interaction with readers or the STid protocol |
| Live timer, lunch tracking, alerts, Finish the day | Payroll |
| History, calendar, day types, Moroccan holidays, Ramadan, balances | Sending data to the employer |
| PDF/CSV export, HR comparison | |
| Widgets, quick-settings tile, manual fixes | |
| **(v2)** Gamification: XP, levels, streaks, goals, trophies | Leaderboards, sharing, anything online |
| **(v2)** English, French, Arabic (RTL) | Other languages |
| Settings file backup + Android backup | M7 (later): fingerprint lock, export all, delete all |

---

## 2. Functional overview (v2)

### 2.1 Navigation

The bottom bar is a floating pill with 5 tabs. The active tab is filled gold and shows its label; the others show only their icon. Each tab is at least 44 × 48 dp.

| Tab | Screen |
|---|---|
| 1 | **Today** |
| 2 | **Calendar** |
| 3 | **History** |
| 4 | **Progress** (new) |
| 5 | **Settings** |

Sub-screens have a "Back" link and no bottom bar: Badge & detection, Privacy & backup, Export evidence, Compare with HR, Add a missed event.

### 2.2 Screens

| Screen | Content (v2) | Entry |
|---|---|---|
| **Today** | Header: date · weather, title, avatar with a gold level ring and level badge (opens Progress). Hero card: status pill (gold "At the office" or coral "Outside"), "Since 08:47 · badge, real time", worked time (big), "of 8:00", progress bar, then Remaining · Done at · Lunch. **Finish the day** button when outside before the target. Streak card (flame, "12-day streak", week dots, XP today). Today's goals (3 rows). | Tab 1 |
| **Today · Finish the day** | Confirmation dialog ("You worked 6h12 of 8h00… 1h48 stays missing… badging in again restarts the day"). After confirming, a "Day ended early" card (hours, missing time, **Resume the day**). | Today |
| **Calendar** | Month header with Hijri months (e.g. "Jumada II – Rajab 1448") and previous/next buttons. Grid starts Monday. Day dots: gold = on target, coral = short or ended early; a ring marks today; weekends are dimmed. Legend. Three stat tiles: days on target, short days, XP this month. "Coming up": holidays and Ramadan. Day types are edited as in v1. | Tab 2 |
| **History** | Week/Month switch. Summary: worked / target, days on target, points. Day rows: day, badge range, total, and a chip ("+40 XP", "Ended early · +20 XP", "In progress"). Tapping a row opens Add a missed event. Stacked buttons: Export evidence (PDF), Compare with the HR file. Untracked days are not shown. | Tab 3 |
| **Progress** (new) | Level card (level, rank name, XP bar, "260 XP to level 8"). Two streak tiles (on time, every badge). Five trophies, with locked ones dimmed. Fair-play line: "Overtime earns no points. Finishing on target does." | Tab 4, avatar, streak card |
| **Settings** | Profile card (photo, name, level · XP). **Work:** daily target, lunch limit, workplace, Badge & detection. **Game:** points & streaks on/off, number of daily goals, celebrations (vibration only / off). **Appearance:** theme, language (EN / FR / ع), Privacy & backup. | Tab 5 |
| **Badge & detection** | Reader card: name and dBm, the rule "The reader badge is the real time; GPS and Wi-Fi only detect…", and today's "every badge" goal. Three exact positions (reader, desk, door after the reader). Signal chips (reader, STid screen, Wi-Fi, GPS backup). Recent detections: a scroll box with 4 rows visible; "Badge · real time" rows are coloured, "Detected · GPS" rows are grey and dashed. | Settings |
| **Privacy & backup** | "Stored on this phone only". What is kept, plus "never kept: the card number STid shows". Copy to Downloads › Hadir and Google backup (toggles), last copy, Save a copy now, Restore from a file. | Settings |
| **Export evidence** | Period. Include: daily times, badge events with source, manual fixes marked as such, points (off by default). PDF/CSV. Summary and "Badge proof on 11 of 12 days". Create the PDF. | History, Compare |
| **Compare with HR** | Imported file, match score ring (%), differences per day (HR vs Hadir), export proof for that day. Match score in the language of the app. | History |
| **Add a missed event** | Entry/Exit, time, reason chips (forgot to badge, reader not seen, phone off, other). Note: "Manual events are marked in exports and earn no points." | Tile, notification, History row |
| **Alerts** (system notifications) | Each move says where its time comes from: "Entry detected (GPS only…)", then "Badge · you arrived · +20 XP — 08:47 is your real time". Lunch start/back, 10 min left, 8 h done. Quiet hours after 19:00. | System |
| **Widgets** | One widget, in the app's colour theme: status, streak, live worked time, time left, break (if taken), done at. Roomy layout from about 296×158 dp, compact below. Background at 70 % opacity. Ongoing notification with **Lunch** and **Fix** actions. | Home screen |

### 2.3 Business rules (configurable defaults)

| Rule | Default |
|---|---|
| Daily target | 8h00 (Mon–Fri); Ramadan 6h00, no lunch expected |
| Lunch limit | **30 min** when a break is taken, usually **12:00–12:30**. The break is **optional** (23 Dec): no goal, XP, streak or trophy, and "done at" never adds one in advance. Default in settings; `WorkRules` keeps 60 only as the test default |
| Lunch detection | First OUT→IN interval ≥ 15 min starting between 11:30 and 15:00 (kept wide so an early or late lunch is still recognised; the usual slot is 12:00–12:30) |
| Lunch warning | 10 min before the limit, then when exceeded |
| **Badge = real time (v2)** | STid's success screen gives the **official time** of an entry or exit. GPS, Wi-Fi and the position check only **detect** that a move happened. When a badge arrives within **20 min** (`badgeConfirmWindow`) after a move that was only detected, it confirms that move, and the event **takes the badge time**. A detected-only event counts as an estimate until a badge confirms it, and stays visibly "Detected · not a badge". |
| Merge window | 5 min: signals in the same direction merge into one event |
| GPS flap | An exit followed by an entry within 3 min, with no badge and nothing manual, is cancelled |
| One badge, two witnesses | Only STid's success screen proves a badge and gives the real time (`STID`). While that screen is read, a pass at the reader (`READER`) makes no move (V2.10.1): it is kept as a raw signal and can only time a move GPS or Wi-Fi detected. When STid reading is off (`readerAlone`, payload `stid_off`), the reader records the move, shown as "Near the reader · badge not confirmed": no `badgeAt`, no goal or XP. The screen within 120 s is the same pass: the event takes the screen's time and becomes a real badge; both raw signals are kept. Before V2.10 the reader was stored as `STID`; that history is not rewritten |
| By hand + badge | A move added by hand and a badge next to it are one move: the badge gives the time, the hand-made one the direction (badge up to 5 min after or before when it arrives; `ManualMatch` within 120 s for stored ones) |
| Correct a move | Tap a move on Today: turn its direction round (MANUAL joins its sources) or remove it. A badge STid confirmed can't be removed. Always an audit revision; raw signals untouched |
| STid reading off | On a work day, a notification opens the accessibility settings as soon as Hadir notices |
| Late signal | A GPS/Wi-Fi signal older than the last move never adds or cancels one; within 5 min and the same direction, it only adds its source |
| Missed-badge alert | 2 min after a detected-only move (1–10 min) |
| **Day closes by itself** | Outside for 30 min with no new entry (`autoEndAfter`): the day closes at the last exit, and "Resume the day" disappears. Any new entry reopens it, so a longer break is still counted in full. Derived on read, never stored. The break-limit alert still fires |
| Day over | `DaySummary.over`: finished with a sure exit, and hours done, or Finish the day, or an exit after 15:00. No more notifications, and STid's screen is ignored until midnight (`StidScreenService.quietUntil`). A new entry or a pass at the reader wakes it. The service itself stays on: Android would not let Hadir switch it back on. A day closed during a long break is not over |
| **Finish the day (v2)** | When outside, with events today and the target not reached, the user can end the day. The timer stops and time after the last exit is no longer "outside". The day shows "Day ended early" with the missing time. **Resume the day** undoes it, and any new entry (badge or manual) reopens the day automatically. |
| Day finished (automatic) | Outside after reaching the target: the day is over, no timer |
| Geofence radius | 150 m, centred on the saved desk |
| Manual events | Always flagged manual, with reason and note, shown in UI and exports, **never earn points** |

### 2.4 Gamification rules (v2)

Design principle: **reward punctuality and honest badging, never extra hours.**

All values are computed from presence events and day plans by a pure `GameEngine`. Nothing is stored, nothing can be edited, and the whole history is recomputed when a rule changes. Turning off "Points & streaks" hides every game element; the data stays.

**Daily goals** (only on work days; off days, holidays, leave and sick days are neutral):

| Goal | Met when | XP |
|---|---|---|
| Arrive on time | First IN is badged (not manual) before **09:00** (setting) | +20 |
| Every badge | Every IN/OUT of the day has a badge (`badgeAt != null`) and none is manual; judged when the day is finished or ended | +20 |

- A day is worth at most **40 XP**. There is **no XP** for hours beyond the target, for manual events, or for a day where every event is manual.
- **Ended early** still keeps the goals it met.
- The History mock-ups show sample values. These rules are the reference.

**Levels:**

| Level | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9+ |
|---|---|---|---|---|---|---|---|---|---|
| Starts at XP | 0 | 100 | 250 | 450 | 700 | 950 | 1200 | 1500 | +350 per level |

Rank names follow the level (e.g. 7 = "Punctual pro" / « Pro de la ponctualité » / «منضبط بامتياز»); the full list lives in the strings.

**Streaks:** consecutive **work days** meeting a goal: on time, every badge. Neutral days don't break a streak. Today counts once its goal is met.

**Trophies** (unlocked once, kept):

| Trophy | Rule |
|---|---|
| Early bird | 10 on-time arrivals |
| Full week | 5 work days on target in one week |
| Every badge | 10 days in a row with every badge |
| Balanced month | Month balance within ±0:15 |
| Ramadan ready | Complete the first Ramadan week on target |

**Celebrations:** a short vibration when a goal or trophy is reached (setting: vibration only / off). No sound, no confetti over content.

---

## 3. Technical choices

| Concern | Choice | Why |
|---|---|---|
| Language / UI | Kotlin, Jetpack Compose + Material 3, custom theme | Native APIs, matches the design |
| Architecture | MVVM, layered (ui / domain / data), `StateFlow` | Testable, one developer |
| DI | Hilt (KSP) | |
| Database | Room (v2 schema, manual migrations) | Local only |
| Settings | DataStore Preferences | |
| Badge signal 1 | **BLE scan for the office reader** (`ReaderScanner`, hardware-filtered `PendingIntent` scan) → `ReaderProximity` | Reader advertises "ARCblue"; works in background |
| Badge signal 2 | **Accessibility service limited to `com.stid.stidmobileid`** (`StidScreenService`), reading "Successful identification" | STid posts no badge notification |
| Detection | Play Services geofencing; Wi-Fi `NetworkCallback` (enter only); `PositionChecker` (exact alarm ~45 s after a badge) | Entry/exit detection, never the time |
| Scheduling | AlarmManager exact alarms; WorkManager for deferrable jobs | |
| Widgets / tile | Glance 1.1.1; `TileService` | |
| Weather | Open-Meteo (no key) | The only network call besides backup |
| Backup | `SettingsBackup` + `HistoryBackup` → one file, `Downloads/Hadir/hadir-backup.json` (type-tagged settings, all signals, events, revisions, calendar) + Android backup limited by `data_extraction_rules.xml` | Survives reinstall. Restore merges with the pure `HistoryMerge`: broken chains are refused, a badge without its STid signal comes back as manual |
| History files | `HistoryFiles` → MediaStore, `Downloads/Hadir/history` (`hadir-YYYY-MM.csv`, `hadir-months.csv`), text from the pure `HistoryCsv` | Readable copy outside the app; Android 10+; setting `history_files` (default on); never read back |
| PDF export | `android.graphics.pdf.PdfDocument` | No dependency |
| HR import | CSV + Excel (lightweight reader); PDF later | |
| **Fonts (v2)** | **Urbanist** (headings, numbers) + **Inter** (body) for Latin; **Cairo** for Arabic (headings and body). Bundled in `res/font`. | Offline, design fidelity |
| **Languages (v2)** | Kotlin string tables: `i18n/Strings.kt` (interface) + `StringsEn` / `StringsFr` / `StringsAr` — a missing translation is a compile error. `AppLanguage` (System/EN/FR/AR) in DataStore, `LocalStrings` + `LocalLayoutDirection` (RTL for Arabic); `Formats` for months, durations, plurals. Notifications, widgets, tile and PDF read the same tables | No library, no AppCompat |
| **Gamification (v2)** | Pure Kotlin `GameEngine` in `domain/game`, no new dependency | Testable and recomputable |
| SDK / build | minSdk 26, target/compile 35, AGP 8.7.3, Kotlin 2.1.0, version catalog | |
| Distribution | GitHub Releases: `Hadir-x.apk` (release, R8) and `Hadir-TEST-x.apk` (debug variant "Hadir Test", `.test` id, test buttons). Same signing key from GitHub secrets for every build. | Updates keep data |

---

## 4. Architecture

```mermaid
flowchart LR
  subgraph Signals["Signals (Android)"]
    RD[BLE reader scan]
    SS[STid success screen]
    GF[Geofence]
    WF[Wi-Fi]
    PC[Position check]
    MN[Manual: fix sheet / tile / notification]
  end
  subgraph Domain["Domain (pure Kotlin)"]
    FE[FusionEngine]
    DC[DayCalculator]
    DP[DayPlanner / MoroccoCalendar]
    AL[AlertPlanner]
    GE[GameEngine v2]
    HM[HrMatcher]
  end
  subgraph Data
    DB[(Room)]
    DS[(DataStore)]
  end
  RD & SS & GF & WF & MN --> SR[SignalRecorder] --> DB
  PC --> DB
  DB --> FE --> DB
  DB --> DC & DP --> UI[Compose UI] & WG[Widgets/tile] & NT[Notifications]
  DC --> GE --> UI & WG & NT
  DS --> FE & DC & DP & AL & GE
  DB --> HM --> UI
```

### 4.1 Signal pipeline

1. Every signal is written as an immutable `raw_signal` row. These rows are never edited or deleted.
2. `FusionEngine.apply` turns a signal into a change to the day's `presence_event`s:
   - **Badge confirms a detected move (v2):** if the last event has no badge, is not manual, and the badge is 0–20 min after it, the badge merges into it. The event's time becomes the badge time and `badgeAt` is set.
   - **Same direction within 5 min:** merge. If this is the first badge on the event, the event takes the badge time.
   - **Badge with no event to confirm:** it switches inside ↔ outside (IN when outside, OUT when inside).
   - **GPS flap** (OUT then IN within 3 min, no badge, not manual): the OUT is cancelled.
   - **Late signal** (detected, stamped before the last event): no new move. Phantom repeats already stored today are removed (`FusionEngine.redundant`) with an audit revision; raw signals are kept.
   - Merges and badge-time moves are saved to the row (`at_utc`, `badge_at_utc`, `sources`).
3. `PositionChecker`, about 45 s after a badge, takes one fix and compares it to the desk and door. It confirms the event, corrects its direction, or deletes it as a walk-past, always with a revision row. It never overrules an event backed by GPS or Wi-Fi.
4. `AlertPlanner` reschedules the lunch warning and lunch-exceeded alerts, the target reached, and the missed badge.
5. `DayCalculator` computes the day on read: inside, outside, lunch, remaining, done-at, `finished`. A day is finished when outside **and** (target reached **or** `rules.dayEnded` **or** outside for `autoEndAfter`, 30 min).
6. **(v2)** `GameEngine` computes goals, XP, level, streaks and trophies on read, from days and events.

### 4.2 Time handling

- Store every timestamp as an `Instant` (UTC millis).
- Day boundaries and display use `ZoneId.of("Africa/Casablanca")`. Never hardcode an offset.
- Inject `Clock`; no `Instant.now()` in domain code.
- **(v2) Display formats:**
  - always 24-hour time, always Western digits (0–9), also in Arabic (`NumberFormat`/`DateTimeFormatter` with `Locale("ar", "MA")` overridden to Latin digits);
  - durations are written `6h12` in EN/FR and `6:12` in AR;
  - Arabic month names are the Moroccan ones (يناير، فبراير، مارس، أبريل، ماي، يونيو، يوليوز، غشت، شتنبر، أكتوبر، نونبر، دجنبر) through a small formatter, because `java.time` uses Levantine names;
  - Hijri dates come from `HijrahDate` + offset, as in v1.

---

## 5. Data model

Room (v2 schema): `raw_signal`, `presence_event` (id, day, direction, at_utc, badge_at_utc, sources, is_manual, reason, note, timestamps), `presence_event_revision`, `day_type`, `ramadan_period`, plus HR import tables. **v2 adds no table**: game data is derived.

**DataStore settings:** everything from v1 (workplace, readers, places, rules, alerts, STid, Wi-Fi, schedule, Ramadan, Hijri offset, theme, weather sky, export name, HR mapping), plus:

| Key | Type | Purpose |
|---|---|---|
| `ended_days` | string set (ISO dates, last 120) | Finish the day (v2) |
| `game_enabled` | bool, default true | Points & streaks (v2) |
| `daily_goals` | int 1–2, default 2 | Number of goals shown (v2) |
| `on_time_before` | int minutes, default 540 (09:00) | "Arrive on time" goal (v2) |
| `celebrations` | `VIBRATE` / `OFF` | (v2) |
| `language` | `SYSTEM` / `EN` / `FR` / `AR` | Mirror of the per-app locale, kept for backup/restore (v2) |

`WorkRules` gets `badgeConfirmWindow` (20 min), `endedDays` and `dayEnded`. `DayPlanner.rulesFor` sets `dayEnded = plan.date in endedDays`, so every screen, widget and alert agrees.

---

## 6. Android integration

### 6.1 Permissions

| Permission | Used for |
|---|---|
| Location (fine + background) | Geofence, position check, Wi-Fi SSID |
| `BLUETOOTH_SCAN` (and legacy BLUETOOTH/ADMIN ≤ API 30) | Office reader |
| Accessibility service (STid package only) | STid success screen |
| `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED` | Alerts, timers, re-registration |
| Wi-Fi / network state | Office Wi-Fi |
| `INTERNET` | Weather only (backup goes through Android) |

### 6.2 Reliability

Everything registered in the background (geofence, Wi-Fi, BLE scan, alarms) is re-created at boot, on app update and at app start. The setup checklist shows every requirement. The test app (`.test`) runs alongside the real one.

### 6.3 Badge detection (summary of Dec 2026 field tests)

- STid gives no badge notification, only a vibration. The notification listener is **not registered**.
- **Reader badge:** the user saves the reader once ("Find my reader"). `ReaderProximity` emits one badge per approach: a strong signal after at least 45 s away, at least 90 s between badges, threshold −70 dBm by default.
- **STid screen:** "Successful identification : …" gives one badge; duplicates within 20 s are ignored. **The card number on that screen is never stored.**
- **STid screen, V2.9.1:** the whole STid window is read (texts and descriptions); a new panel counts as soon as the previous one is gone. A visit without a success message leaves one note in the badge log (count and one masked line). Detection health tells "allowed" from "really running", and Bluetooth switched off; the reader scan restarts when Bluetooth comes back.
- **Exact positions:** reader, desk, and the door after the reader. Each is saved with "I'm here" (best of 4 fixes). Saving the desk re-centres the geofence on it.

### 6.4 HR import, exports, backup

- **HR import and exports:** unchanged from v1. Exports mark manual events; **(v2)** they can optionally include points, off by default.
- **Backup:**
  - automatic copy of the settings file after every settings change;
  - Save/Restore through the system file picker;
  - Android backup of the settings, profile photo and database.
- **Updates:** keep data as long as every APK is signed with the same key.

---

## 7. Security and privacy

- No backend, no analytics, no ads, no crash SDK. Network is used only for weather (Open-Meteo) and Android's own backup.
- Never log locations, SSIDs, notification or screen text in release builds.
- Raw signals and revisions are append-only.
- Game values are derived, so the log stays the only source of truth.
- Manual events can never earn points.

---

## 8. Project structure (v2 additions in bold)

```text
app/src/main/java/ma/qallidi/hadir/
├─ data/        db/ prefs/ repository/
├─ domain/
│  ├─ model/   engine/ (FusionEngine, DayCalculator, DayPlanner, AlertPlanner, OfficePositions, ReaderProximity, StidScreenMatcher, HrMatcher…)
│  └─ **game/** (**GameEngine, GameRules, Level, Streak, Trophy**)
├─ signals/     geofence/ wifi/ reader/ stid/ position/ SignalRecorder
├─ alerts/  evidence/  widget/  tile/
└─ ui/
   ├─ theme/    (**v2 tokens, Cairo font, RTL-aware icons**)
   ├─ components/ (**PillNav, GoalRow, StreakCard, XpChip, TrophyTile, StatusPill**)
   ├─ navigation/ (**5 tabs**)
   └─ screens/ today, calendar, history, **progress**, settings (badge, privacy), export, compare
app/src/main/java/ma/qallidi/hadir/i18n/   Strings, StringsEn/Fr/Ar, Lang, Formats (**v2**)
```

---

## 9. Design tokens (v2 · dark)

The palette takes the colours of the company logo: gold, coral and ink. **The logo itself is never shown.**

| Token | Value | Use |
|---|---|---|
| background | `#0E0D16` + glows: gold `rgba(247,179,43,.20)` top-left, coral `rgba(238,96,73,.18)` top-right | Screen |
| surface / surface2 | `#1A1923` / `#262433` | Cards / dialogs, inputs |
| line | `rgba(255,255,255,.08)` | Borders, dividers |
| ink / ink2 / muted | `#FBF6EE` / `#D8D2CA` / `#A9A3AE` | Text |
| **gold** (primary) | `#F7B32B`, on-gold text `#1A1206`, tint `rgba(247,179,43,.15)` | Active tab, primary buttons, XP, trophies, on-target |
| gold light | `#FFC94D`, tint `rgba(255,201,77,.14)` | "At the office" pill |
| **coral** | `#F2735C` (text), `#EE6049` (fills), tint `rgba(238,96,73,.17)` | Outside, lunch, short or ended early, exits |
| progress gradient | `#F7B32B → #EE6049` | Day bar |
| detected-only | `muted` text, 1 px dashed `rgba(255,255,255,.28)` | "Detected · GPS" chips |
| hero card | gradient `#2B2116 → surface` | Today hero, level card |

**Typography:**

| Role | Latin | Arabic |
|---|---|---|
| Titles | Urbanist 26–30 / 700 | Cairo 700 |
| Numbers | Urbanist, tabular figures: timer 52, stats 19–24 | Urbanist (digits stay Latin) |
| Body | Inter 13–15 | Cairo |
| Labels | Inter 11–12 | Cairo 11–12 |

**Shapes:** cards 20 dp, small tiles 16, chips and pills 999, buttons 16. Touch targets ≥ 44 dp. Icons: outline, 2 px stroke; chevrons and back arrows are mirrored in RTL.

**Light theme:** v1 light tokens stay until a v2 light palette is designed (open point §12-3).

**Colour themes (V2.7, `AppStyle`, key `app_style`):** **Gold** (default, tokens above; follows Auto / Light / Dark), **Velvet** (burgundy `#16080F` / `#2A1120`, champagne accent `#E9C08A`, rose for outside; always dark), **Violet** (white cards with 26 dp corners on lavender `#F1F0F8`, accent `#7A00E6`, saturated violet hero with white text through `OnHero`, green entries; always light), **Azure** (white cards with soft shadows, blue accent `#2563EB`, pastel tiles; always light). Same layout and token names everywhere (`gold` = the theme's accent, `coral` = its "outside" colour). The widget follows the theme.

---

## 10. Languages (v2)

- **Source of truth for wording:** the microcopy table on the canvas ("Microcopy · EN / FR / AR") and the v2 artboards. The style is short, calm and specific: what happened, then what to do.
- **French:** uses « vous ».
- **Arabic:** Modern Standard Arabic addressing the user directly. "البطاقة" for the badge, "قارئ البطاقات" for the reader, "تمرير البطاقة" for badging. Western digits, Moroccan month names.
- **RTL:**
  - use `start`/`end` everywhere, never `left`/`right`;
  - mirror directional icons (chevrons, back) but not clocks or checkmarks;
  - number runs stay LTR inside RTL text (`dir="ltr"` / Unicode isolates `\u2068…\u2069`);
  - progress bars fill from the start side.
- **Plurals:** Android `plurals` resources. Arabic needs every form: zero, one, two, few, many, other (e.g. 12 يومًا, 9 أيام, يومان).
- **No hardcoded user-facing strings** from v2 on: every text is a member of `Strings`, implemented in the three languages.
- **Before release:** the Arabic text needs a native read-through (open point §12-2).

---

## 11. Testing strategy

- **Domain, JVM (highest priority):**
  - FusionEngine: badge moves a detected event to its time; GPS entry 14 min before the badge stays an entry; flaps; out-of-order signals;
  - DayCalculator: finished, ended early, reopen;
  - DayPlanner: `dayEnded`;
  - **GameEngine:** each goal, XP cap, no XP for manual events or overtime, neutral days, streak breaks, level thresholds, trophies;
  - HrMatcher, AlertPlanner, Morocco calendar, positions, reader proximity.
- **Formatting:** Arabic digits stay Latin, Moroccan month names, plural forms.
- **UI checks:**
  - screenshots of each screen in EN/FR/AR on the Honor X8a (392 dp) and with large font;
  - **RTL pass** on every screen.
- **Field checklist:** a full office day; leaving early with Finish the day; badge then GPS late; GPS early then badge; reboot; battery saver.

---

## 12. Open points

| # | Question | Status |
|---|---|---|
| 1 | Lunch limit | **Done:** 30 min, 12:00–12:30 |
| 2 | Arabic native review of all strings | To do before release |
| 3 | v2 light theme palette | Later |
| 4 | XP values and level table, after two weeks of use | Tune after field test |
| 5 | HR report sample (PDF import) | Pending |
| 6 | M7: fingerprint lock, export all, delete all | Deferred |

---

## 13. Risks

| Risk | Mitigation |
|---|---|
| OEM kills background work | Battery exemption, health checks, missed-badge alert, manual fix |
| STid changes its success screen text | Configurable matcher, raw text never stored except the verdict, reader badge as second source |
| Reader not seen (phone in a bag, Bluetooth off) | STid screen as second source; the GPS/Wi-Fi detection stays visible as "not a badge" until fixed |
| Gamification pushes the wrong behaviour | No XP for overtime or manual events; neutral days; can be turned off |
| RTL layout bugs | Use `start`/`end` only, an RTL screenshot pass, mirrored-icon list |
| Wrong Arabic wording | Microcopy table, native review |

---

## 14. Delivery plan

**v1:** done, M1–M6.

| # | Milestone | Content |
|---|---|---|
| V2.0 | Rules | Badge = real time (`badgeConfirmWindow`, event takes the badge time, "Badge · real time" / "Detected · not a badge" labels); Finish the day (`ended_days`, `dayEnded`, confirm dialog, Resume, auto-reopen); lunch limit 30 min — **code on the PC (19 Dec), waiting for push + CI** |
| V2.1 | Foundations | v2 tokens, Cairo font, Kotlin string tables EN/FR/AR, language switch, RTL, formatters — **code on the PC (19 Dec)** |
| V2.2 | Screens | Pill navigation with 5 tabs; Today, Calendar, History, Settings, Badge & detection, Privacy, Export, Compare and Add a missed event restyled to the v2 artboards — **code on the PC (19 Dec)** |
| V2.3 | Game | `GameEngine` and tests; Progress screen; streak card, goals, XP chips, level ring; Game settings; celebrations (short vibration) — **code on the PC (19 Dec)** |
| V2.4 | Surfaces | Widgets (ring + streak), notifications wording (detected vs badge, XP), QS tile, ongoing notification actions — **code on the PC (19 Dec); first full compile = CI** |
| V2.5 | QA | EN/FR/AR screenshots, RTL pass, Arabic review, field test, release |
| M7 | Later | Fingerprint lock, export all, delete all |

---

## Appendix A — Decision log (Dec 2026)

- **14 Dec:** v0.1 of this DAT; M1–M6 delivered through December.
- **16 Dec:** STid gives no badge notification. The badge comes from the reader (BLE) and from the STid success screen (accessibility, STid only). The notification listener is unregistered.
- **17 Dec:** a reader badge records the entry or exit by itself. Exact positions added: reader, desk, door. Settings survive a reinstall (file + Android backup). Responsive pass for the Honor X8a. Logo F "Clock check" chosen. Separate test app.
- **17–19 Dec:** v2 design: gamification, EN/FR/AR, new navigation, palette from the logo colours.
- **19 Dec:**
  - **The reader badge is the real time;** GPS and Wi-Fi only detect;
  - **Finish the day** added;
  - this DAT moves to **v2.0** before v2 coding starts.
