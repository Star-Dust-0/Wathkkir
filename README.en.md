<div align="center">
  <img src="docs/icon.png" width="120" height="120" alt="App icon">
  <h1>Wathkkir (وذكّر)</h1>
  <p><b>Keeping up with your prayers and your adhkar.</b></p>
  <p>Accurate prayer times for your location, per-prayer adhan and iqama alerts, a Qibla compass, a Hijri date converter, and an azkar library with statistics that track your daily commitment — in a modern One UI-inspired design.</p>

  <p>
    <img src="https://img.shields.io/badge/platform-Android-green?logo=android" alt="Android">
    <img src="https://img.shields.io/badge/platform-Wear%20OS-blue?logo=wearos" alt="Wear OS">
    <img src="https://img.shields.io/badge/UI%20languages-11-orange" alt="11 languages">
  </p>

  <p><b><a href="README.md">🇪🇬 النسخة العربية</a></b></p>
</div>

---

## 📑 Contents

- [Overview](#-overview)
- [Key features](#-key-features)
- [New in 4.2.0 & Watch 2.1.0](#-new-in-420--watch-210)
- [New in 4.1.0 & Watch 2.0.0](#-new-in-410--watch-200)
- [New in 4.0](#-new-in-40)
- [New in 3.8](#-new-in-38)
- [New in 3.7](#-new-in-37)
- [Gallery](#-gallery)
- [Watch app](#-watch-app)
- [Supported languages](#-supported-languages)
- [Download](#-download)

---

## 🌙 Overview

Wathkkir is an open-source Android app that brings the everyday tools a Muslim needs into one place: astronomically accurate prayer times, fully customizable per-prayer alerts, morning and evening azkar with Hisn al-Muslim, a digital tasbeeh counter, and a Qibla compass — all with full right-to-left support and an interface translated into eleven languages.

## ✨ Key features

| Area | Features |
|---|---|
| 🕌 **Prayer times** | Automatic location via GPS or manual country/city selection, eight certified calculation methods (Egyptian General Authority, Umm al-Qura, Muslim World League, ISNA, University of Karachi, Kuwait, Qatar, Dubai), Asr juristic choice (Shafi'i or Hanafi), high-latitude rules, and manual per-prayer minute adjustments plus a Hijri date offset. |
| 🔔 **Prayer alerts** | An independent bell for each of the six prayer rows (including Shuruq), delivered as notifications, one-minute timing resolution (at adhan time or any number of minutes before, typed or dragged), **iqama reminder notifications** with per-prayer delays (Fajr 25 min, Dhuhr/Asr/Isha 20 min, Maghrib 10 min), **automatic Do-Not-Disturb** between adhan and iqama, **an independent sound per prayer** that follows the chosen adhan, a tone you pick from your device files, or a soundless notification, and **an independent vibration** per prayer. |
| 🧭 **Qibla compass** | An elegant dial that follows the system light/dark theme: a smoothly rotating tick ring with degree labels every 30°, a large heading readout with the direction name, a Kaaba marker at the Qibla bearing that turns green with a haptic tick within 3°, magnetic-declination correction to true north based on your location, and a calibration prompt when sensor accuracy drops. |
| 🕰️ **Optional times** | Optional prayer-screen rows: Imsak (10 minutes before Fajr), Duha, Midnight, and Qiyam (start of the last third of the night) — enabled from Settings as needed. |
| 📅 **Date converter** | One box with a One UI direction switch (Gregorian to Hijri or Hijri to Gregorian), a month list that follows the direction, and a centered "Today" button. Umm al-Qura calendar, weekday shown. |
| 📿 **Azkar & Hisn al-Muslim** | The complete Hisn al-Muslim library in chapters, custom azkar organized with colored tags, favorites, timed reminders, and preloaded prophetic duas. |
| 📊 **Statistics** | Daily commitment tracking: azkar read today, this week, and this month, plus a day-streak counter. |
| 🔢 **Tasbeeh** | A digital counter that keeps your progress even after the app is closed. |
| 📱 **Lock-screen widgets** | Fully customizable widgets (colors, background, text) showing prayer times on the lock screen. |
| 🎨 **Personalization** | Eleven UI languages with full RTL and LTR support, light/dark/system themes, and multiple Arabic fonts (Cairo, Naskh, Amiri, Ruqaa). |
| **Fajr full-screen alarm** | with its own settings page: tone or audio file, volume, vibration, ring before and/or after the adhan, ring duration, snooze length, test button. |
| **One UI style menus and dialogs** | everywhere, with Apply and Cancel on pickers. They follow the font size you choose. |
| **Font size** | a 9-step slider in Settings > Appearance. |
| **Widgets** | live previews in the picker on Android 15+. |
| **Onboarding and icon** | New onboarding, new icon, and the name Wathkkir (وذكّر) in every language. |
| **Time wheels** | the selected value sits inside the selection band, and AM/PM is a plain two-item wheel with no looping. |

## 🆕 New in 4.2.0 & Watch 2.1.0

- **Higher efficiency in widgets & UI**: removed per-minute widget alarms in favor of prayer/midnight boundary alarms, removed `OneUIWidget` `saveLayer`/`BlurMaskFilter`, recycled bitmaps after IPC with `ComponentCallbacks2`, isolated the 1 Hz countdown leaf, added pre-packaged SQLite FTS4 city search (`cities.db`), and streamed `HisnImporter` with Room v9→10.
- **Security & Google Play compliance**: raised phone `minSdk` to `24`, removed `USE_EXACT_ALARM` from phone, eliminated background `startActivity()` calls with API 34+ `canUseFullScreenIntent()` guards, enforced fail-closed SHA-256 + signature verification and download host allowlist in the updater, set `exported="false"` on lock widget receivers, and gated watch debug extras behind `BuildConfig.DEBUG`.
- **Modern native Android architecture**: extracted shared `:core-prayer` JVM module, migrated all 11 locales (431 strings + 7 CLDR plurals) to Android XML resources with Per-App Language API (`locales_config.xml`), replaced dynamic `getIdentifier()` lookups with static `R.*` refs, enabled `isShrinkResources = true`, deduplicated 6 TTF fonts, adopted M3 `TimePicker`/`TimeInput`, exposed the API 31+ Material You Dynamic Color toggle, and migrated `FajrPreferences` to **Jetpack DataStore**.
- **Watch App 2.1.0 (Wear OS)**: upgraded complications to 24h `ComplicationDataTimeline` (removing legacy alarm receivers), added multi-entry `TimelineBuilders.Timeline` to `PrayerTileService`, and migrated the Watch UI to **Wear Compose Material 3 (1.5.0)**.

## 🆕 New in 4.1.0 & Watch 2.0.0

### Critical Prayer Alerts & Auto-DND Fixes

- **Reliable Auto-DND restoration**: fixed a scheduling bug where `KIND_DND_OFF` was cancelled and pushed to tomorrow whenever the Iqama notification fired, when Iqama gap was `0`, or when Isha crossed midnight. Also preserves the user's original DND filter across duplicate calls, commits DND state synchronously, checks policy access before clearing state, refreshes DND permission on resume in the prayer alert dialog, and restores owned DND immediately when disabling Auto-DND or tapping "Prayed".
- **True Silent & Vibrate-Only channels**: explicitly calls `setSound(null, null)` on silent and vibrate-only notification channels so Android no longer plays the default notification sound.
- **Full-screen prayer alerts & Fajr alarm**: registered `PrayerAlertActivity` in `AndroidManifest.xml`, eliminated double audio on Fajr alarm, honored `maxDurationMinutes`, kept screen awake on API 27+, fixed MediaPlayer leak, and cancelled the Fajr notification on dismiss.
- **Hardened boot & exact-alarm recovery**: reschedules Hijri events and dhikr reminders on boot/date-change/exact-alarm permission changes, adds a 2s jitter buffer against duplicate triggers, and catches background coroutine errors.

### Battery, Widgets & Qibla Improvements

- **Major widget battery savings**: stops strict `setExactAndAllowWhileIdle` per-minute wakeups while the screen is off, replaces the 1-slot `timesCached` with a 3-day cache, caches LockWidget typefaces, caches `wallblur` fallback on Android 13+, sets `updatePeriodMillis="0"` on lock widgets, gates Samsung FaceWidget updates to Samsung devices, and fixes Lock-screen Tasbeeh tap-to-increment.
- **Qibla compass**: pauses 50Hz sensors and frame loop on `ON_PAUSE`, fixes green alignment indicator on `TYPE_ROTATION_VECTOR` devices, cleans up partial sensor registration, and respects `AppHaptics.enabled`.
- **Smarter GPS fix**: fixes race condition with `AtomicBoolean`, aborts immediately if no provider registers, and avoids prematurely cancelling GPS on a coarse network fix.

### Native Android, Predictive Back & UX

- **Predictive Back Animations**: added interactive `PredictiveBackHandler` to `OneUIDrawer` and `Onboarding`, and preserved native predictive back-to-home when editing existing widgets in `WidgetConfigActivity`.
- **Live language & UI polish**: bottom tabs, drawer items, and widget config options now update immediately on language change; fixed `TasbeehScreen` back button & accessibility, `PrayerTrackerScreen` future-prayers-of-today marking, `OneUIMenuItem` icons & destructive styling, navigation bar contrast, `OneUIBottomBar` blur downsampling, and `isShrinkResources = true` for smaller release APKs.

### Watch App 2.0.0 (Wear OS)

- **Full prayer calculation sync**: the watch now syncs calculation method, Asr juristic choice, high-latitude rule, per-prayer minute adjustments, and Hijri offset from the phone, with a forced manual "Sync now" and automatic Tile refresh.
- **Watch battery optimizations**: removed 5-minute complication polling (`UPDATE_PERIOD_SECONDS = 0`) in favor of exact boundary alarms (including `NextTimeComplication`), optimized `PrayerTileService` freshness for Wear OS 4+ `DynamicInstant`, fixed cold-wake Adhan notification locale, and eliminated double vibration.

## 🆕 New in 4.0

### New

- **Iqama gap for each prayer**: set the time between the adhan and the iqama for each prayer separately, from Settings → Location and times → Iqama gap, 0 to 60 minutes. Zero means no iqama for that prayer. Sunrise has no iqama, and Friday Dhuhr stays without one.
- **App permissions page**: one page listing every permission the app asks for, with its state and a short explanation, opened from Settings.

### Improvements

- **A clearer prayer alert sheet**: the bell now sits beside the prayer name in the sheet header, the first row reads "Adhan sound notification", and the tone button lines up with the switches.
- **"Location and times" header** in Settings instead of "Location".
- **Bottom spacing**: a wider bottom inset and a reserved navigation slot, so the last item no longer touches the edge.
- **Selection mark in the adhan sound list**: the check mark for the chosen sound is green; every other selection in the app is unchanged.

### Fixes

- **Pre-adhan reminder**: it could fail to arrive. The cause is fixed; it now arrives on the same day and on later days after rescheduling.
- **"Choose country and city"**: the row now opens the city list as it should.
- **"Auto silent during prayer"**: now works after fixing the access permission, explains the reason before asking, and is requested on first launch.

### Watch app 1.3.0

- **Iqama gap follows the phone**: the watch countdown now uses the same per-prayer iqama gap set in the phone app; the values arrive with the location sync over the Data Layer.
- **Safe defaults**: when the values are not there yet (an older phone or a first sync), the watch keeps working with 25/20/20/10/20 instead of losing the countdown.

## 🆕 New in 3.8

### New features

- **In-app updates**: an "Update available" card appears on the home screen and in Settings. One tap downloads the update and opens the install screen. The check runs once a day and can be turned off in Settings.
- **Worldwide cities database**: more than 70,000 cities available in search.

### Fixes

- **Prayer highlight during iqama**: the current prayer stays highlighted until the iqama ends.
- **"Prayer done" button**: now records the correct prayer in the prayer tracker.
- **Settings consistency**: uniform dividers, and selector buttons keep one size when pressed or selected.

## 🆕 New in 3.7

- **A second adhkar book**: the complete Nawawi Adhkar alongside Hisn al-Muslim, with search and favorites.
- **Custom tasbeeh target**: choose the count you want to reach, from 1 to 10000.
- **Six bundled adhan sounds**: Makkah, Madinah (the default), Egyptian, Al-Quds, Rashid Al-Afasy, and Al-Qatami, each with a play preview, a "Takbir only" option per sound, and the option to add your own sound from your device.
- **One alert mode with three states**: sound with vibration, vibration only, or a silent notification, and your existing settings move over automatically. Alerts arrive precisely on time and are automatically rescheduled after the device reboots. Each prayer has its own settings sheet via a long-press on its bell: timing, iqama reminder, and automatic DND. If the Do-Not-Disturb policy permission is missing, the app routes you to the system permission screen.
- **An independent sound per prayer**: follow the chosen adhan, pick a tone from your device files, or get a soundless notification.
- **Prayer tracker**: log what you prayed each day, browse earlier days, and open the month grid from the calendar icon to jump to any day.
- **A "Prayer done" action** on the adhan and iqama notifications logs the prayer in the tracker right away.
- **A "Did you pray?" card** on the home screen asks after a prayer's time starts, with a switch in Settings.
- **The bottom tab now reads "Adhkar"** instead of "Hisn al-Muslim", and there is a new line on the About page.

## 📸 Gallery

<div align="center">
  <table>
    <tr><td align="center"><img src="docs/screenshots/3.7/adhkar-nawawi.png" width="200" alt="Nawawi Adhkar"><br><sub>Nawawi Adhkar</sub></td><td align="center"><img src="docs/screenshots/3.7/tasbeeh-target.png" width="200" alt="Tasbeeh target"><br><sub>Tasbeeh target</sub></td><td align="center"><img src="docs/screenshots/3.7/adhan-sounds.png" width="200" alt="Adhan sounds"><br><sub>Adhan sounds</sub></td></tr>
    <tr><td align="center"><img src="docs/screenshots/3.7/prayer-tracker.png" width="200" alt="Prayer tracker"><br><sub>Prayer tracker</sub></td><td align="center"><img src="docs/screenshots/3.7/month-grid.png" width="200" alt="Month grid"><br><sub>Month grid</sub></td><td align="center"><img src="docs/screenshots/3.7/prayer-sound.png" width="200" alt="Per-prayer sound"><br><sub>Per-prayer sound</sub></td></tr>
    <tr><td align="center"><img src="docs/screenshots/3.7/notification-done.png" width="200" alt="Prayer done action in the notification"><br><sub>"Prayer done" in the notification</sub></td><td align="center"><img src="docs/screenshots/3.7/settings-alerts.png" width="200" alt="Alert mode"><br><sub>Alert mode</sub></td><td align="center"><img src="docs/screenshots/3.7/about-feedback.png" width="200" alt="Feedback in About"><br><sub>Feedback in About</sub></td></tr>
    <tr><td align="center"><img src="docs/screenshots/3.7/surah-name.png" width="200" alt="A long surah by name"><br><sub>A long surah by name</sub></td><td align="center"><img src="docs/screenshots/04-prayer.png" width="200" alt="Prayer screen"><br><sub>Prayer screen</sub></td><td align="center"><img src="docs/screenshots/05-fajr-alarm.png" width="200" alt="Fajr alarm"><br><sub>Fajr alarm</sub></td></tr>
    <tr><td align="center"><img src="docs/screenshots/06-hisn.png" width="200" alt="Hisn Al-Muslim"><br><sub>Hisn Al-Muslim</sub></td><td align="center"><img src="docs/screenshots/07-reminders.png" width="200" alt="Did you pray? card"><br><sub>"Did you pray?" card</sub></td><td align="center"><img src="docs/screenshots/08-calendar.png" width="200" alt="Calendar"><br><sub>Calendar</sub></td></tr>
    <tr><td align="center"><img src="docs/screenshots/09-qibla.png" width="200" alt="Qibla"><br><sub>Qibla</sub></td><td align="center"><img src="docs/screenshots/10-menu.png" width="200" alt="One UI style menus"><br><sub>One UI style menus</sub></td><td align="center"><img src="docs/screenshots/11-dialog.png" width="200" alt="Dialogs"><br><sub>Dialogs</sub></td></tr>
    <tr><td align="center"><img src="docs/screenshots/01-language.png" width="200" alt="Onboarding: language"><br><sub>Onboarding: language</sub></td><td align="center"><img src="docs/screenshots/02-calculation.png" width="200" alt="Calculation method"><br><sub>Calculation method</sub></td><td align="center"><img src="docs/screenshots/03-alerts.png" width="200" alt="Enable alerts"><br><sub>Enable alerts</sub></td></tr>
    <tr><td align="center"><img src="docs/screenshots/14-time-picker.png" width="200" alt="Reminder times"><br><sub>Reminder times</sub></td><td align="center"><img src="docs/screenshots/12-converter-g2h.png" width="200" alt="Date converter: Gregorian to Hijri"><br><sub>Gregorian to Hijri</sub></td><td align="center"><img src="docs/screenshots/13-converter-h2g.png" width="200" alt="Date converter: Hijri to Gregorian"><br><sub>Hijri to Gregorian</sub></td></tr>
  </table>
</div>

## ⌚ Watch app

The watch app is a separate download and runs on Wear OS 3 and newer. Its features:

- **Prayer times on your wrist**: the next prayer with its remaining time, both Hijri and Gregorian dates, and the full day list.
- **A Tile with a progress arc** showing the run-up to the next prayer, plus an iqama countdown after the adhan, with a preview in the tile picker.
- **Watch-face complications**: a next-prayer countdown with a progress ring, next prayer time, Hijri date, Gregorian date, or both dates together.
- **Adhan alert on the watch** with a choice of alert style: a regular notification or a full-screen notification.
- **Qibla compass** on the watch.
- **One UI style settings** organized in sections: Appearance (patterned backgrounds, theme colours, font style, and font size), Notifications, Language & location (sync with the phone or choose manually), and an "About this app" section showing the version.

<div align="center">
  <table>
    <tr><td align="center"><img src="docs/screenshots/w01-tile.png" width="170" alt="Watch tile"><br><sub>Watch tile</sub></td><td align="center"><img src="docs/screenshots/w02-main.png" width="170" alt="Main screen"><br><sub>Main screen</sub></td><td align="center"><img src="docs/screenshots/w03-countdown.png" width="170" alt="Countdown complication"><br><sub>Countdown complication</sub></td></tr>
    <tr><td align="center"><img src="docs/screenshots/w06-friday-times.png" width="170" alt="Friday prayer times"><br><sub>Friday prayer times</sub></td><td align="center"><img src="docs/screenshots/w05-theme-colors.png" width="170" alt="Theme colors"><br><sub>Theme colors</sub></td><td align="center"><img src="docs/screenshots/w04-qibla.png" width="170" alt="Qibla compass"><br><sub>Qibla compass</sub></td></tr>
  </table>
</div>

## 🌍 Supported languages

العربية · English · Français · Deutsch · Español · Italiano · Türkçe · اردو · Indonesia · Русский · Português

## 📥 Download

- [Releases page](https://github.com/Star-Dust-0/Wathkkir/releases) for phone and watch APKs.

---

<p align="center"><sub>City data from <a href="https://www.geonames.org">GeoNames</a>, licensed under <a href="https://creativecommons.org/licenses/by/4.0/">CC BY 4.0</a>.</sub></p>

<div align="center">
  <br>
  <b><a href="https://instinct.com">brought to you by Instinct</a></b>
  <p>Mohamed Elnaggar</p>
  <p><i>Please keep us in your prayers.</i></p>
</div>
