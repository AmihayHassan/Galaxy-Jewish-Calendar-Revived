**English** | [עברית](README.he.md)

# לוח שנה עברי · Galaxy Jewish Calendar Revived

A simple Hebrew calendar for Android: Hebrew and Gregorian months, holidays, Shabbat and holiday entry/exit times, daily zmanim (Or HaChaim method), and your own events with reminders. Everything is computed on the phone with [KosherJava](https://github.com/KosherJava/zmanim); no internet, no account, no ads. The app itself is in Hebrew.

The design is inspired by the Jewish calendar of the old Galaxy devices.

> **Unofficial.** This is an independent, from-scratch open-source project. It is not affiliated with, endorsed by or derived from the code of Samsung or any Samsung app. "Galaxy" is only a reference to the phones many of us use, and to the look that inspired this app. No Samsung code, icons or strings are included.

<p align="center">
  <img src="docs/screenshots/home.png" width="19%" alt="Month view">
  <img src="docs/screenshots/day.png" width="19%" alt="Day sheet with events">
  <img src="docs/screenshots/times.png" width="19%" alt="Times of day">
  <img src="docs/screenshots/event.png" width="19%" alt="Event form">
  <img src="docs/screenshots/settings.png" width="19%" alt="Settings with live preview">
</p>

*Month, day events, times of day (Jerusalem), event form, settings with a live preview.*

**Status:** work in progress. The app builds and its logic is covered by unit tests, but it has not been tried on many devices yet. Expect rough edges and please report them.

## Features

- Month view in Hebrew or Gregorian calendar, with the other date shown small in each day (optional) and holiday names or a dot.
- Bottom card with the selected day, a line for Shabbat/holiday entry and exit, and the next event.
- Times of day for the selected day (Or HaChaim: sunrise, latest Shema and prayer, midday, mincha, sunset, nightfall and more). The card says which method it follows, right under the title; a place card (closed until you tap it) shows the place name, latitude, longitude (directions as צ׳ ד׳ מז׳ מע׳) and elevation. Mincha Gedola is 30 temporal minutes after midday.
- Candle lighting minutes before sunset: 18 (default), presets, or your own number.
- Events: one-time, daily, weekly, monthly and yearly (Gregorian or Hebrew), reminders by notification, delete with undo.
- Time-of-day reminders: a notification before, at or after any time of day (for example every day, 5 minutes after nightfall) or candle lighting, once (on any day you pick, today by default) or on the days you choose; silent on Shabbat and holidays by default (turning that off asks "are you sure?"); all seven days are always offered. Hold a time on the times card to set a reminder for it. The list is behind the bell on the card and in Settings. A day is chosen only for a one-time reminder; candle lighting repeats every Shabbat and holiday eve. The next moment is worked out from the saved place and only that one is scheduled.
- Go to any date by columns, quick jump or typing.
- Export and import events as `.ics` (works with Google Calendar and others). Hebrew repeats are exported as separate dated events for a time you choose, because other calendars have no Hebrew repeat.
- Dark theme, large touch targets, high contrast, TalkBack labels, follows the system font and respects the system "remove animations" setting. Short, smooth motion (switches and option marks, the date picker's sliders and wheels, the day change, the day sheet, message bar, button press), all off when animations are removed. The date picker refuses impossible typed dates (no 30 February, no day 32). Swipe the calendar for months, the bottom card for days, and the event row to page through a day's events. In the day sheet swipe sideways for the next or previous day. The day sheet and the times-of-day card close by pulling them down, with the X, or with the wide "close" button at the bottom; the event form rises from the bottom, and every screen shares one title bar (see [DESIGN.md](DESIGN.md)). Events and settings are included in Android's backup, so a reinstall or a new phone can bring them back; the app's own export is the safest copy.

## Install

Download the APK from the [Releases](../../releases) page and open it on the phone (Android 8 or newer; you may need to allow installing from your browser or file manager). Releases are built by GitHub Actions from a version tag and come with a `SHA256SUMS.txt` file. You can also build it yourself (below).

## Privacy

The only permission that matters is location (to pick the place for the times and the elevation). The place is updated every time you open the app or come back to it, so after travelling, for example from Tel Aviv to Jerusalem, the times follow you once you open the app and the phone has a fix (the app does not track you in the background). If no location can be found, the last saved place is kept; before any location was ever found, Jerusalem is used. The place is saved on the phone and the app sends nothing anywhere. One caveat: to show the city name the app asks the phone's built-in geocoder, which on most phones contacts the system's location service over the internet; without it the place is simply called "המיקום שלי" ("my location"). Notifications are used for event and time-of-day reminders. Events stay in a private database on the phone.

## Build

Needs JDK 17 and the Android SDK (platform 35).

```
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The APK is created in `app/build/outputs/apk/debug/`. Create `local.properties` with `sdk.dir=<path to your Android SDK>` if Gradle cannot find it.

The launcher icon is a simple generic vector calendar (`app/src/main/res/drawable/ic_launcher_foreground.xml`); a nicer one is planned.

### Tests

- Unit and UI tests: `./gradlew testDebugUnitTest` (about 30 s, no phone). Besides the calendar, zmanim, events and `.ics` logic, it drives the real screens on the JVM with Robolectric (`app/src/test/.../ui/App*Test.java`): launch, swipe, wheels, creating, editing and deleting events, settings, export. Robolectric has no real pixels, text measurement or keyboard.
- Lint: `./gradlew lintDebug`. CI runs it with the tests, and a lint error fails the build (for example a call to an Android function newer than Android 8).
- On-device tests (slower; for what only a real screen shows): connect a phone with USB debugging, install the debug APK and run `python tools/e2e/e2e.py` (Python 3, `adb` on the path or in the SDK folder). It drives the real app through uiautomator and prints one PASS/FAIL line per test; see the header of `tools/e2e/e2e.py`. `python tools/e2e/screens.py` retakes the README screenshots the same way (fake time, Jerusalem, sample events).

## Contributing

Issues and pull requests are welcome, including a professional icon, nicer (fast) motion, fixes and tests. See [CONTRIBUTING.md](CONTRIBUTING.md) for what is needed and the few project rules (clean room, plain Java and Views, Hebrew RTL, large high-contrast UI).

## License

GPL-3.0, see [LICENSE](LICENSE). KosherJava is LGPL-2.1.
