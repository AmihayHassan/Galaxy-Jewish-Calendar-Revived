# לוח שנה עברי · Galaxy Jewish Calendar Revived

A simple Hebrew calendar for Android with Hebrew dates, holidays and daily zmanim (Or HaChaim method, computed on the phone with KosherJava, no internet needed).

לוח שנה עברי פשוט לאנדרואיד: תאריך עברי, חגים וזמני היום, מחושבים במכשיר.

> **Unofficial.** This is an independent, from-scratch open-source project. It is not affiliated with, endorsed by or derived from the code of Samsung or any Samsung app. "Galaxy" is only a reference to the phones many of us use. No Samsung code, icons or strings are included.

**Status:** early work in progress (phase 0: empty app that builds and installs).

## Build

Needs JDK 17 and the Android SDK.

```
./gradlew assembleDebug
```

The APK is created in `app/build/outputs/apk/debug/`. Create `local.properties` with `sdk.dir=<path to your Android SDK>` if Gradle cannot find it.

## License

GPL-3.0, see [LICENSE](LICENSE). Libraries and fonts used keep their own open licenses (KosherJava: LGPL-2.1, Heebo font: OFL).
