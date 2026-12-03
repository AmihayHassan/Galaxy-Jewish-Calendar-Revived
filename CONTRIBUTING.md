# Contributing · תרומה לפרויקט

**English** | [עברית](#עברית)

Thanks for helping! This is a small, fast, clean-room Hebrew calendar for Android. Good contributions of any size are welcome: bug reports, fixes, a better icon, nicer motion, tests.

## Ways to help

- **Bugs and ideas:** open an issue. Say the phone, Android version and what you did; a screenshot helps. Reports in English or Hebrew are fine.
- **A professional icon:** the launcher icon is a simple generic vector for now. An adaptive icon is two vector drawables in `app/src/main/res/drawable/`: `ic_launcher_foreground.xml` (108x108dp canvas, keep the important part inside the central 66dp) and `ic_launcher_monochrome.xml` (single colour, for themed icons); the background colour is `@color/ic_launcher_background`. Send the vector drawables plus the source (SVG or similar). It must be your own work, offered under GPL-3.0 (or CC0), and must not copy Samsung's or anyone else's artwork.
- **Effects and animations:** keep them fast (about 150 ms or less; the app is tiny and must feel instant), put durations in `ui/Motion.java`, and make them respect the system "remove animations" setting.
- **Code fixes:** see below.

## Rules of the project

- **Clean room.** Do not copy code, icons or strings from Samsung's calendar or any other app whose licence does not allow it. Do not look at decompiled code when contributing.
- Plain Java and plain Android Views: no AppCompat, Material, Compose or other UI library. Avoid new dependencies.
- The app is in Hebrew and always right to left. Keep the Hebrew wording, large touch targets (48dp or more), high contrast (the user base includes weak eyesight) and TalkBack labels.
- Logic that does not need Android belongs in `calendar/`, `zmanim/` or `events/` with JUnit tests.

## Before you open a pull request

1. Build and run the unit tests: `./gradlew testDebugUnitTest assembleDebug` (JDK 17, Android SDK 35).
2. If you touched the UI and have a phone: `python tools/e2e/e2e.py` (see the header of that file).
3. Keep the pull request small and about one thing; describe what you changed and how you checked it. Include a screenshot for visual changes.

By contributing you agree that your work is licensed under GPL-3.0 like the rest of the project.

---

## עברית

תודה על העזרה! זהו לוח שנה עברי קטן ומהיר לאנדרואיד, שנכתב מאפס ("clean room"). כל תרומה טובה מתקבלת בברכה: דיווחי באגים, תיקונים, אייקון מקצועי יותר, אפקטים נעימים, בדיקות.

### דרכים לעזור

- **באגים ורעיונות:** פתחו issue. כתבו איזה טלפון, איזו גרסת אנדרואיד ומה עשיתם; צילום מסך עוזר. אפשר בעברית או באנגלית.
- **אייקון מקצועי:** האייקון הנוכחי הוא וקטור כללי פשוט. אייקון אדפטיבי הוא שני קבצי וקטור ב־`app/src/main/res/drawable/`: `ic_launcher_foreground.xml` (קנבס 108x108dp, החלק החשוב בתוך 66dp המרכזיים) ו־`ic_launcher_monochrome.xml` (צבע אחד, לאייקונים נושאיים); צבע הרקע הוא `@color/ic_launcher_background`. שלחו את קבצי הווקטור יחד עם המקור (SVG וכדומה). העבודה חייבת להיות שלכם, ברישיון GPL-3.0 (או CC0), ואסור שתעתיק יצירה של סמסונג או של מישהו אחר.
- **אפקטים ואנימציות:** שיהיו מהירים (בערך 150 מילישניות ומטה; האפליקציה זעירה וצריכה להרגיש מיידית), עם משכים בקובץ `ui/Motion.java`, ובהתחשבות בהגדרת המערכת "הסר אנימציות".
- **תיקוני קוד:** ראו להלן.

### כללי הפרויקט

- **Clean room.** אין להעתיק קוד, אייקונים או מחרוזות מלוח השנה של סמסונג או מכל אפליקציה אחרת שהרישיון שלה אינו מתיר זאת, ואין להשתמש בקוד מפוענח.
- Java פשוט ו־Views פשוטים של אנדרואיד: בלי AppCompat, Material, Compose או ספריית ממשק אחרת. כדאי להימנע מתלויות חדשות.
- האפליקציה בעברית ותמיד מימין לשמאל. שמרו על הנוסח העברי, על כפתורים גדולים (48dp ומעלה), על ניגודיות גבוהה (חלק מהמשתמשים עם ראייה חלשה) ועל תוויות ל־TalkBack.
- לוגיקה שאינה תלויה באנדרואיד שייכת ל־`calendar/`, `zmanim/` או `events/` עם בדיקות JUnit.

### לפני pull request

1. בנו והריצו את בדיקות היחידה: `./gradlew testDebugUnitTest assembleDebug` (JDK 17, Android SDK 35).
2. אם שיניתם את הממשק ויש לכם טלפון: `python tools/e2e/e2e.py` (ראו את ראש הקובץ).
3. שמרו על pull request קטן ועל נושא אחד; תארו מה שיניתם ואיך בדקתם, והוסיפו צילום מסך לשינוי חזותי.

בתרומתכם אתם מסכימים שהעבודה תהיה ברישיון GPL-3.0 כמו שאר הפרויקט.
