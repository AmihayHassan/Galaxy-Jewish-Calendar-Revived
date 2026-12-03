# לוח שנה עברי · Galaxy Jewish Calendar Revived

A simple Hebrew calendar for Android: Hebrew and Gregorian months, holidays, Shabbat and holiday entry/exit times, daily zmanim (Or HaChaim method), and your own events with reminders. Everything is computed on the phone with [KosherJava](https://github.com/KosherJava/zmanim); no internet, no account, no ads.

לוח שנה עברי פשוט לאנדרואיד: חודש עברי ולועזי, חגים, כניסת וצאת שבת וחג, זמני היום (שיטת אור החיים), ואירועים אישיים עם תזכורות. הכל מחושב במכשיר, בלי אינטרנט ובלי פרסומות.

> **Unofficial.** This is an independent, from-scratch open-source project. It is not affiliated with, endorsed by or derived from the code of Samsung or any Samsung app. "Galaxy" is only a reference to the phones many of us use. No Samsung code, icons or strings are included.

**Status:** work in progress. The app builds and its logic is covered by unit tests, but it has not been tried on many devices yet. Expect rough edges and please report them.

## Features

- Month view in Hebrew or Gregorian calendar, with the other date shown small in each day (optional) and holiday names or a dot.
- Bottom card with the selected day, a line for Shabbat/holiday entry and exit, and the next event.
- Times of day for the selected day (Or HaChaim: sunrise, latest Shema and prayer, midday, mincha, sunset, nightfall and more).
- Candle lighting minutes before sunset: 18 (default), presets, or your own number.
- Events: one-time, daily, weekly, monthly and yearly (Gregorian or Hebrew), reminders by notification, delete with undo.
- Go to any date by columns, quick jump or typing.
- Export and import events as `.ics` (works with Google Calendar and others). Hebrew repeats are exported as separate dated events for a time you choose, because other calendars have no Hebrew repeat.
- Dark theme, large touch targets, high contrast, TalkBack labels, follows the system font and respects the system "remove animations" setting.

## Privacy

The only permission that matters is location, used on the phone to pick the place for the times and the elevation. It is saved on the phone and never sent anywhere. Notifications are used for event reminders. Events stay in a private database on the phone.

## Build

Needs JDK 17 and the Android SDK (platform 35).

```
./gradlew testDebugUnitTest assembleDebug
```

The APK is created in `app/build/outputs/apk/debug/`. Create `local.properties` with `sdk.dir=<path to your Android SDK>` if Gradle cannot find it.

The launcher icon is a simple generic vector calendar (`app/src/main/res/drawable/ic_launcher_foreground.xml`); a nicer one is planned.

### Tests

- Unit tests (calendar, zmanim, events, `.ics`): `./gradlew testDebugUnitTest`.
- On-device tests: connect a phone with USB debugging, install the debug APK and run `python tools/e2e/e2e.py` (Python 3, `adb` on the path or in the SDK folder). It drives the real app through uiautomator and prints one PASS/FAIL line per test; see the header of `tools/e2e/e2e.py`.

## Contributing

Issues and pull requests are welcome. The code is plain Java with no AppCompat or other UI library; logic that does not need Android lives in `calendar/`, `zmanim/` and `events/` and has JUnit tests. Please keep the Hebrew wording and the large, high-contrast look.

## License

GPL-3.0, see [LICENSE](LICENSE). KosherJava is LGPL-2.1.
