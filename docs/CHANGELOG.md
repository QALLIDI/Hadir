# Changelog

## V2 (December 2026)

- **V2.11.1** Once the day is over: no more notifications, and STid's screen is not read until the next day or a new entry.
- **V2.11** Tap a move to correct its direction or remove it. A move added by hand and the badge next to it are one move. Notification when STid reading is turned off.
- **V2.10.1** Walking past the reader without a badge no longer makes a move while STid's screen is read; today's false exits are repaired. A badge STid accepted is never deleted as a walk-past.
- **V2.10** Only STid's success screen confirms a badge, and its time replaces the reader's. Near the reader without it: "badge not confirmed".
- **V2.9.3** The day closes by itself after 30 min outside without a new entry; "Resume the day" is then hidden.
- **V2.9.2** A badge seen by both the reader and STid's screen counts once; doubles stored today are repaired.
- **V2.9.1** STid success screen read more reliably; alerts when the STid service has stopped or Bluetooth is off; reader scan restarts with Bluetooth.
- **V2.9** Full backup and restore (settings, history, evidence, calendar) in one file, for a reinstall. History saved by itself in `Downloads/Hadir/history`: one CSV per month and one line per month in `hadir-months.csv`.
- **V2.8** New logo "La journée" (app icon and notification icon). README rewritten for new users.
- **V2.7** Colour themes: Gold, Velvet, Violet, Azure, for the app and the widget. Bigger widget text, 70 % opacity.
- **V2.6** One widget with live timers, detection health screen, tamper-evident signal log, fingerprint lock. Only STid makes a real badge; late GPS signals no longer add phantom moves; the lunch break is optional.
- **V2.0 – V2.5** New design, points and streaks, English / French / Arabic.

## Earlier milestones

**Badge detection** (this commit)

- Logo: "La journée", violet night — the workday as a ring around you (app icon and notification icon).

- Screens match the design: Settings › **Badge & detection** (reader, exact positions, Wi-Fi, recent badges) and Settings › **Privacy & backup** (save/restore settings) are now their own screens.

- Exact positions (Settings › Badge): badge reader, desk, company door. After each badge Hadir checks where you went (desk = entry, door = exit), fixes a wrong entry/exit and ignores walking past the reader. The office zone is centred on the desk.

- Settings survive a reinstall: automatic copy in Downloads/Hadir/hadir-settings.json, Settings › Backup to save/restore, and Google backup for settings + history.

- Day finished: leaving after reaching your target ends the day: no running timer (app, notification, widget), and the time after you left no longer counts as outside.

- Main signal: STid's "Successful identification" panel, read by Hadir's accessibility service (STid app only; Setup › See STid badges).

- STid Mobile ID only vibrates when you badge (no notification), so Hadir now notices the office STid reader over Bluetooth: being right next to it counts as a badge.
- Settings › Badge › **Find my reader**: stand at the entrance reader, pick the strongest device. Sensitivity slider (dBm).
- A reader badge records the entry/exit by itself (no GPS needed); GPS or Wi-Fi within 5 minutes just add to the same event.
- STid's permanent "Bluetooth enabled" notification (shown when the STid app is opened) is ignored, so it's never counted as a badge.
- Fixes: profile photo row layout, moon position.

**M6 – final design and widgets** (this commit)

- Design: live weather sky behind every screen (sunny, cloudy, rain, storm, fog; night version in dark mode) from the office's weather; Urbanist + Inter fonts; profile photo and initials; theme switch (System / Light / Dark) in Settings › Appearance.
- Widgets: Today (status, worked/target, lunch, done at), Time left, Month balance.
- Quick-settings tile: shows inside/outside, tap to add a missed event.
- Notification buttons: "I badged" (marks the badge, logged as a manual confirmation) and "Fix it".

**M4 – history and calendar · M5 – evidence** (this commit)

- History: week/month bars against the target, totals, balance, average arrival and lunch, day list.
- Calendar: month grid, tap a day to mark leave, sick, holiday, remote or off; work week; Moroccan public holidays built in; Ramadan dates (estimated, adjustable, confirmable) with a 6h target and no lunch alerts.
- Today and alerts use the day's real target (holiday, Ramadan, day off).
- Export: PDF (A4 attendance record) or CSV for a week, month or 3 months, shared from the phone.
- Compare with HR: import the HR report (Excel or CSV), pick the columns once, see matches, differences and missing days, share the comparison as PDF.
- Release builds: R8-optimised, not debuggable, no test buttons.

**M3 – badge and Wi-Fi** (this commit)

- STid: reads only STid Mobile ID's notifications (observe-only). Every one is classified (badge, failed, duplicate…) and shown in Settings › Badge › Recent STid notifications, so the rules can be tuned to STid's real wording. Badges confirm the current entry/exit, or mark one by themselves.
- Office Wi-Fi: add the network from Settings; connecting to it records an entry (merged with GPS). Losing it is kept as evidence only.
- Releases on GitHub with a stable signing key.

**M2 – real detection and alerts**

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
