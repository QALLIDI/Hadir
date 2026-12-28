<p align="center"><img src="docs/images/logo.png" width="128" alt="Hadir logo: a violet ring filling up around a person"></p>

<h1 align="center">Hadir · حاضر</h1>

<p align="center"><b>Know how long you've really been at work.</b><br>
An Android app that records when you enter and leave the office, and keeps the proof on your phone.</p>

<p align="center"><a href="https://github.com/QALLIDI/Hadir/releases/tag/latest"><b>Download the latest APK</b></a></p>

![The Today screen in the four colour themes](docs/images/themes.png)

*Hadir* (حاضر) means "present" in Arabic. The pictures on this page are design mockups with sample data.

## What it does

- **Live timer:** time worked today, time left and the time your day is done.
- **Automatic entries and exits:** from your STid badge, with GPS and office Wi-Fi as backup.
- **Honest record:** a badge is shown as "real time"; a GPS or Wi-Fi detection is clearly marked "not a badge"; anything you add by hand is marked as manual.
- **Alerts:** missed badge, lunch limit, daily target reached.
- **History and calendar:** weeks, months, balance, leave, sick days, Moroccan holidays and Ramadan hours.
- **Reports:** export to PDF or CSV, and compare day by day with the report from HR.
- **Extras:** home-screen widget, quick-settings tile, four colour themes, fingerprint lock, optional points and streaks.
- **English, French and Arabic.**

![The home-screen widget in the four colour themes](docs/images/widgets.png)

## What you need

- An Android phone with **Android 8 or newer** and Google Play services. There is no iPhone version.
- For real badge times: **STid Mobile ID** on the same phone, used to badge at your office.

No STid? Hadir still works with GPS and Wi-Fi, but moves are then marked "Detected · not a badge", and you can add or correct them by hand.

## Install

1. On your phone, open the [latest release](https://github.com/QALLIDI/Hadir/releases/tag/latest).
2. Download **`Hadir-….apk`**. (`Hadir-TEST-….apk` is a separate test app with fake signals: you don't need it.)
3. Open the file. If Android asks, allow your browser or file manager to install unknown apps.

To update later, install the new APK over the old one. Your data stays.

### Reinstall without losing your data

1. **Before uninstalling**, open **Settings › Privacy & backup** and tap **Save a copy now**. Hadir also keeps an automatic copy in `Downloads/Hadir/hadir-backup.json` (Android 10 or newer).
2. Reinstall Hadir. In **Settings**, tap **Reinstalled Hadir?**, then **Restore from a file**, and pick the backup.
3. Go through the **Setup** list again: Android always asks for permissions again after a reinstall.

This brings back your settings, history, badge evidence and calendar. The profile photo and an imported HR report have to be added again.

## Set it up (about 10 minutes)

Do steps 1 and 2 anywhere, and steps 3 to 5 at the office.

### 1. Allow what Hadir needs

Open **Settings** in Hadir and go through the **Setup** list:

| Step | Why |
|---|---|
| Precise location | To know when you reach the office |
| Location all the time | Choose **Allow all the time**, so it works with the app closed |
| Notifications | Timer and alerts |
| Alerts on time *(optional)* | Otherwise alerts may be a few minutes late |
| See STid badges | Turns on Hadir's accessibility service, which reads only the STid app's success screen |
| Nearby devices | To notice the badge reader over Bluetooth |
| No battery limits *(optional, recommended)* | Stops Android from pausing detection |

If Android says **"Restricted setting"** at the STid step: open the phone's *App info* for Hadir, tap **⋮**, then **Allow restricted settings**, and try again.

### 2. Enter your work rules

Under **Work**, set your daily target, lunch limit and missed-badge delay. Your work week and Ramadan dates are in the **Calendar** tab.

### 3. Set your workplace

At the office entrance, tap **Use my current location**. You can also paste coordinates or a Maps link. A radius of 150 m suits most buildings.

### 4. Save your badge reader

Open **Badge & detection**. Stand right in front of the reader, tap **Find my reader** and choose the device with the strongest signal.

Then, under **Exact positions**, stand at each spot (reader, desk, door) and tap **I'm here**. This is how Hadir tells an entry from an exit.

### 5. Add the office Wi-Fi (optional)

On the same screen, connect to the office Wi-Fi and tap **Add**.

### 6. Make it yours

Under **Appearance**, choose the language, a theme (Gold, Velvet, Violet or Azure) and the fingerprint lock. To add the widget, long-press your home screen, choose **Widgets**, then **Hadir**.

## Use it every day

1. **Badge as usual.** Hadir records the entry or exit by itself.
2. **Look at the widget or the Today screen** to see the time left.
3. **Forgot to badge?** Badge if you still can. Otherwise tap **Add a missed event** on Today and give the reason: the entry is marked as manual.
4. **Leaving early?** Once outside, tap **Finish the day**.
5. **Need proof?** Go to **History › Export evidence** for a PDF or CSV, or **Compare with the HR file** to see the differences.

## If something doesn't work

| Problem | Try this |
|---|---|
| Nothing is detected | **Settings › Detection health** shows what is blocked, with a **Fix** button |
| It stops after a few hours | Remove battery limits for Hadir. On Honor, Xiaomi, Oppo or Samsung, also allow auto-start |
| Badges are missed | In **Badge & detection**, move the reader sensitivity towards −90 |
| A move says "badge not confirmed" | Hadir saw the reader but not STid's success screen. Check that its accessibility service is on, and leave the success screen open for 2 seconds |
| Walking past the reader counts as a move | Move the sensitivity towards −50, and save the desk and door positions |
| The café next door counts as the office | Make the workplace radius smaller |
| The widget looks old | Open Hadir once, or remove the widget and add it again |

## Privacy

- Your times, places and badges stay **on your phone**. No account, no ads, no tracking.
- The internet is used only for the weather, which sends your office position rounded to about 1 km to Open-Meteo.
- Hadir never stores the card number shown by STid.
- If Google backup is on for your phone, Android can include Hadir's data in it.
- Your history is also saved as Excel files in `Downloads/Hadir/history`: one per month, and `hadir-months.csv` with a line per month (Android 10 or newer). The fingerprint lock doesn't protect these files; you can turn them off in **Settings › Privacy & backup**.
- The full backup in `Downloads/Hadir/hadir-backup.json` contains your times and your saved places. It is not encrypted, so be careful where you share it.

**Hadir only observes.** It doesn't badge for you, and it can't open doors or send anything to the badge reader. It's a personal record, not your employer's official one.

## For developers

- [Architecture and rules](docs/DAT.md) · [Changelog](docs/CHANGELOG.md) · [Coding rules](CLAUDE.md) · [Third-party licences](docs/THIRD_PARTY.md)
- Kotlin, Jetpack Compose, Room, Hilt, Glance. Minimum SDK 26.

Open the folder in Android Studio, or with Gradle 8.11.1:

```bash
gradle testDebugUnitTest assembleDebug
```

Every push to `main` runs the tests, builds the APKs and replaces the **latest** release. A tag such as `v2.8.0` makes a normal release. APKs are signed with one key, kept in the GitHub secrets `HADIR_KEYSTORE_BASE64`, `HADIR_KEYSTORE_PASSWORD`, `HADIR_KEY_ALIAS` and `HADIR_KEY_PASSWORD`, so updates install over each other.

---

Made by **QALLIDI Mohammed Amine** with Claude · 2026
