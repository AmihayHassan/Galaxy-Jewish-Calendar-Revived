**English** | [עברית](README.he.md)

# לוח שנה עברי · Galaxy Jewish Calendar Revived

A simple Hebrew calendar for Android: Hebrew and Gregorian months, holidays, Shabbat and holiday entry/exit times, daily zmanim (Or HaChaim method), and your own events with reminders. Everything is computed on the phone with [KosherJava](https://github.com/KosherJava/zmanim); no account, no ads. The app itself is in Hebrew.

Inspired by the Jewish calendar of the old Galaxy devices.

> **Unofficial.** An independent, from-scratch open-source project, not affiliated with or derived from Samsung or any Samsung app. "Galaxy" only refers to the phones many of us use and the look that inspired this app. No Samsung code, icons or strings are included.

<p align="center">
  <img src="docs/screenshots/home.png" width="30%" alt="Month view">
  <img src="docs/screenshots/day.png" width="30%" alt="Day sheet with events">
  <img src="docs/screenshots/times.png" width="30%" alt="Times of day">
</p>
<p align="center">
  <img src="docs/screenshots/event.png" width="30%" alt="Event form">
  <img src="docs/screenshots/reminders.png" width="30%" alt="Time-of-day reminders">
  <img src="docs/screenshots/settings.png" width="30%" alt="Settings with live preview">
</p>

**Status:** beta (0.x). Covered by unit tests, but not yet tried on many devices. Please report rough edges.

## Features

- Month view, Hebrew or Gregorian, with holidays and Shabbat/holiday entry and exit times.
- Times of day (Or HaChaim) for any day, calculated for your place and elevation; the card says which method it follows. Candle lighting is 18 minutes before sunset by default, or your own number.
- Events: one-time, daily, weekly, monthly and yearly (Gregorian or Hebrew), with reminders and undo for delete. A Hebrew day 30 falls on the 29th in a 29-day month, and an Adar I or II yearly event falls in Adar in a plain year.
- Time-of-day reminders: before, at or after any time of day, or candle lighting; once or on chosen days; silent on Shabbat and holidays by default.
- Daily learning for any date, offline: Daf Yomi (Bavli), Yerushalmi Yomi (Vilna and Oz VeHadar), Dirshu Amud Yomi, Mishna Yomit, Perek Yomi, Nach Yomi, Rambam (one and three chapters), Sefer HaMitzvot, Chofetz Chaim, Shemirat HaLashon, Tanya Yomi, Tehillim by the day of the month and Arukh HaShulchan Yomi. Opened from the ⋮ menu; the cycles to show are chosen in the settings.
- Go to any date; export and import events as `.ics` (Hebrew repeats are exported as dated events, because other calendars have no Hebrew repeat).
- Dark theme, large high-contrast targets, TalkBack labels, follows the system font size and "remove animations".

Known limits: the 400 soonest event reminders are armed at once (Android allows about 500 alarms) and the rest later; import keeps up to 10,000 new events from the first 8 MB; far north or south, days without sunrise or sunset show "no upcoming reminder". Built for Israel: Shabbat and holiday silence follows one day of yom tov.

## Install

Download the APK from [Releases](../../releases) and open it on the phone (Android 8 or newer). Releases are built by GitHub Actions from a version tag and come with `SHA256SUMS.txt`. To update, install a newer APK over the old one (same signing key, so your data stays), or use "Check for updates" in Settings.

## Privacy and permissions

The app sends nothing anywhere except the update check. What each permission is for:

- **Location**: the place for the times and the elevation. Read when you open the app, never in the background. The place is stored on the phone only and is not in Android's backup. With no location, the last saved place is used, or Jerusalem.
- **Internet**: only to ask GitHub whether a newer release exists, when you press the button or, if you chose, once a day when the app opens. No personal data is sent and nothing is downloaded by itself.
- **Notifications**: event and time-of-day reminders.
- **Exact alarms**: so reminders ring on time.
- **Run at startup**: to set the reminders again after a reboot, a clock change, an app update, or when exact alarms are allowed again.

To show the city name the app asks the phone's built-in geocoder, which on most phones contacts the system's location service; without a name the place is called "מיקום לא ידוע" ("unknown place"). Events and settings are in a private database on the phone and in Android's backup; the app's own export is the safest copy.

## Build

JDK 17 or newer and the Android SDK (platform 35); Gradle comes with the project.

```
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The APK is in `app/build/outputs/apk/debug/`. Create `local.properties` with `sdk.dir=<path to your Android SDK>` if Gradle cannot find it. Tests run on the JVM with Robolectric, no phone needed; `tools/e2e/` has scripts for a real device or emulator.

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for the project rules (clean room, plain Java and Views, Hebrew RTL, large high-contrast UI) and [DESIGN.md](DESIGN.md) for the look.

## License

GPL-3.0, see [LICENSE](LICENSE). KosherJava (3.1.0) is LGPL-2.1. The daily-learning tables in `app/src/main/assets/learning/` are generated by `tools/learning/` from [@hebcal/learning](https://github.com/hebcal/hebcal-learning) (BSD-2-Clause, notice in [docs/licenses/hebcal-learning.txt](docs/licenses/hebcal-learning.txt)).
