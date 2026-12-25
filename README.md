**English** | [עברית](README.he.md)

# לוח שנה עברי · Galaxy Jewish Calendar Revived

A simple Hebrew calendar for Android: Hebrew and Gregorian months, holidays, Shabbat and holiday entry/exit times, daily zmanim (Or HaChaim method), and your own events with reminders. Everything is computed on the phone with [KosherJava](https://github.com/KosherJava/zmanim); no account, no ads. The app itself is in Hebrew.

Inspired by the Jewish calendar of the old Galaxy devices.

> **Unofficial.** An independent, from-scratch open-source project, not affiliated with or derived from Samsung or any Samsung app. "Galaxy" only refers to the phones many of us use and the look that inspired this app. No Samsung code, icons or strings are included.

<p align="center">
  <img src="docs/screenshots/home.png" width="23%" alt="Month view">
  <img src="docs/screenshots/day.png" width="23%" alt="Day sheet with events">
  <img src="docs/screenshots/times.png" width="23%" alt="Times of day">
  <img src="docs/screenshots/learning.png" width="23%" alt="Daily learning">
</p>
<p align="center">
  <img src="docs/screenshots/event.png" width="23%" alt="Event form">
  <img src="docs/screenshots/reminders.png" width="23%" alt="Time-of-day reminders">
  <img src="docs/screenshots/settings.png" width="23%" alt="Settings with live preview">
</p>

**Status:** covered by unit and UI tests, but not yet tried on many devices. Please report rough edges.

## Features

- Month view, Hebrew or Gregorian, with holidays, Shabbat, holiday and fast start and end times, and a tab on the day card with the week's parasha. The times card adds the molad on Shabbat Mevarchim and on the day of the molad.
- Times of day (Or HaChaim) for any day, calculated for your place and elevation; the card says which method it follows. Candle lighting is 18 minutes before sunset by default, or your own number.
- Events: one-time, daily, Sunday to Thursday or on days you choose, weekly, monthly and yearly (Gregorian or Hebrew), with reminders and undo for delete. A repeating event's reminder is silent on Shabbat and holidays unless you allow it; the form lists the next starts, and the month grid marks such days with a ring instead of a dot. A Hebrew day 30 falls on the 29th in a 29-day month, and an Adar I or II yearly event falls in Adar in a plain year.
- Time-of-day reminders: before, at or after any time of day, or candle lighting; once or on chosen days; silent on Shabbat and holidays by default.
- Counting the Omer (ספירת העומר): during the count, a badge on the home card opens a card with the day, the weeks and all 49 days, and the days of the count carry a small ear of barley in the month grid (not in high contrast). Two reminders, in the evening and a make-up the next day, by a time of day or at a fixed hour; "already counted", on the card or on the evening notification, silences the make-up.
- Daily learning for any date, offline: Daf Yomi (Bavli), Yerushalmi Yomi (Vilna and Oz VeHadar), Dirshu Amud Yomi, Mishna Yomit, Perek Yomi, Nach Yomi, Rambam (one and three chapters), Sefer HaMitzvot, Chofetz Chaim, Shemirat HaLashon, Tanya Yomi, Tehillim by the day of the month and Arukh HaShulchan Yomi. Opened from the ⋮ menu; the cycles to show are chosen in the settings (none until you choose).
- Go to any date; back up and restore events as `.ics` files from Settings (Hebrew repeats are exported as dated events, because other calendars have no Hebrew repeat).
- Search and the days ahead (⋮ menu): the coming days with a holiday or an event, ten at a time, and one search over your events, holidays and weekly portions, narrowed to any one of them; a tap goes to the day.
- Three color palettes (classic, modern and מגן עיניי), a dark, light or automatic (follows the phone) theme and a high-contrast switch; large targets, TalkBack labels, follows the system font size and "remove animations".

Known limits: the 400 soonest event reminders are armed at once (Android allows about 500 alarms) and the rest later; import keeps up to 10,000 new events from the first 8 MB; far north or south, days without sunrise or sunset show "no upcoming reminder". Built for Israel: Shabbat and holiday silence follows one day of yom tov.

## When does the day change?

The app works like a regular calendar, with the Hebrew calendar as a strong layer on top.

- **At nightfall (צאת הכוכבים):** the Hebrew date, holiday name, weekly portion and Omer count move to the next day, and in Hebrew mode the month grid moves with them. The evening Omer reminder rings then.
- **At midnight:** everything else, so it stays easy to manage: the Gregorian date, times of day, events and their reminders, daily learning and new events. After nightfall these still belong to the day that is ending.

## Install

Download the APK from [Releases](../../releases) and open it on the phone (Android 8 or newer). Releases are built by GitHub Actions from a version tag and come with `SHA256SUMS.txt`. To update, install a newer APK over the old one (same signing key, so your data stays), or use "Check for updates" in Settings.

## Privacy and permissions

The app itself goes online for two things only, both with GitHub: the update check and the profile pictures in Settings. No personal data is sent. What each permission is for:

- **Location**: the place for the times and the elevation. Read when you open the app, never in the background. The place is stored on the phone only and is not in Android's backup. With no location, the last saved place is used, or Jerusalem.
- **Internet**: to ask GitHub whether a newer release exists, when you press the button or, if you chose, once a day when the app opens; and, in Settings, to show the GitHub profile pictures of the author and of the project's contributors (kept on the phone for a week). GitHub sees your IP address. No update is downloaded by itself.
- **Notifications**: event and time-of-day reminders.
- **Exact alarms**: so reminders ring on time.
- **Run at startup**: to set the reminders again after a reboot, a clock change, an app update, or when exact alarms are allowed again.

To show the city name the app gives the coordinates to the phone's built-in geocoder, which on most phones contacts the system's location service; without a name the place is called "מיקום לא ידוע" ("unknown place"). Events and settings are stored privately on the phone and are part of Android's backup; for events, the app's own export is the safest copy.

## Build

JDK 17 or newer and the Android SDK (platform 35); Gradle comes with the project.

```
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The APK is in `app/build/outputs/apk/debug/`. Create `local.properties` with `sdk.dir=<path to your Android SDK>` if Gradle cannot find it. Tests run on the JVM with Robolectric, no phone needed; `tools/e2e/` has scripts for a real device or emulator.

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for the project rules (clean room, plain Java and Views, Hebrew RTL, large high-contrast UI) and [DESIGN.md](DESIGN.md) for the look.

## License

GPL-3.0, see [LICENSE](LICENSE), with the additional terms in [NOTICE](NOTICE): every version keeps the credit of the original author and contributors, and a modified one is marked as such. KosherJava (3.1.0) is LGPL-2.1. The daily-learning cycles in `calendar/learning/` follow [@hebcal/learning](https://github.com/hebcal/hebcal-learning) (BSD-2-Clause, notice in [docs/licenses/hebcal-learning.txt](docs/licenses/hebcal-learning.txt)). Most icons are from [Lucide](https://lucide.dev) (ISC) and the GitHub mark is from [Feather](https://feathericons.com) (MIT); both notices are in [docs/licenses/lucide.txt](docs/licenses/lucide.txt).
