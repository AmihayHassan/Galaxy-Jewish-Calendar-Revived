# Contributing · תרומה לפרויקט

**English** | [עברית](#עברית)

Thanks for helping! This is a small, fast, clean-room Hebrew calendar for Android. Good contributions of any size are welcome: bug reports, fixes, nicer motion, tests.

## Ways to help

- **Bugs and ideas:** open an issue. Say the phone, Android version and what you did; a screenshot helps. Reports in English or Hebrew are fine.
- **Effects and animations:** keep them short (200-260 ms, small, eased in and out with the curves in `ui/Motion.java`; the app is tiny and must feel instant), put durations in `ui/Motion.java`, only move what changed, and make them respect the system "remove animations" setting. The look, spacing and motion rules are in [DESIGN.md](DESIGN.md).
- **Code fixes:** see below.

## Rules of the project

- **Clean room.** Do not copy code, icons or strings from Samsung's calendar or any other app whose license does not allow it. Do not look at decompiled code when contributing.
- Plain Java and plain Android Views: no AppCompat, Material, Compose or other UI library. Avoid new dependencies.
- The app is in Hebrew and always right to left. Keep the Hebrew wording, large touch targets (48dp or more), high contrast (the user base includes weak eyesight) and TalkBack labels.
- Every screen follows [DESIGN.md](DESIGN.md): reuse `TopBar` for title bars, `Sheet` for cards, and the tokens in `ui/Colors.java`, `ui/Type.java` and `ui/Motion.java`. Cards are for short pick-or-read content; typing and unsaved work belong on a full page.
- Logic that does not need Android belongs in `calendar/`, `zmanim/` or `events/` with JUnit tests.
- Ask for today's date or the time of day through `Today`, never `LocalDate.now()` or `LocalTime.now()`, so a test can set the clock.

## Before you open a pull request

1. Build and run the unit and UI tests (no phone needed): `./gradlew testDebugUnitTest lintDebug assembleDebug` (JDK 17 or newer, Android SDK 35). UI flows are Robolectric tests in `app/src/test/.../ui/`; extend `AppDriver`.
2. Only if you touched something a real screen decides (layout, fonts, the keyboard, animation feel) and have a phone: `python tools/e2e/e2e.py` (see the header of that file).
3. Keep the pull request small and about one thing; describe what you changed and how you checked it. Include a screenshot for visual changes.

By contributing you agree that your work is licensed under GPL-3.0 like the rest of the project.

## Developer notes

- **On-device tests (`tools/e2e/`):** install the debug build (`./gradlew installDebug`), then `python tools/e2e/e2e.py` (`--list`, names such as `t06`, or `--slow`). **They erase the debug app's data** (`com.galaxyjewishcalendar.revived.debug`; an installed release is not touched). With more than one device, set `ANDROID_SERIAL` to pick one; set `ADB` if adb is not in the default Windows SDK folder. `tools/e2e/screens.py` retakes the README screenshots: it erases that data too, needs Pillow, and its cropping fits a 1272×2772 phone.
- **A fixed date or time (debug builds only):** `adb shell am start -S -n com.galaxyjewishcalendar.revived.debug/com.galaxyjewishcalendar.revived.MainActivity --es fakeDate 2027-06-05T20:30` opens the app as if it were then (Jerusalem time; with no `T…` part, noon). `--ei fakeNowMin 510` sets only the "now" line of the times card (minutes after midnight).
- **Daily-learning test values:** `tools/learning/` writes them from @hebcal/learning (`npm ci && npm run generate`).

## Keeping the docs true (people and AI coding agents alike)

A pull request is finished only when the documentation matches the change. In the same PR:

- **Retire what you fulfilled.** If this file or a README says something is wanted, planned or "for now" (for example "the launcher icon is a simple generic vector; a professional icon is welcome"), update or delete that text once your change delivers it.
- **Behavior changed?** Update the Features and Privacy text, and retake the screenshots in `docs/screenshots/` that changed (Jerusalem as the place, sample Hebrew events, no personal data, no status bar).
- **Two languages, one truth.** Keep `README.md` and `README.he.md` in step, and the English and Hebrew halves of this file.
- **Tests.** Add or adjust unit and UI tests (`app/src/test/`), and the on-device tests in `tools/e2e/` when a real screen matters, for what you changed.

**Who decides.** Anyone may open a pull request, from a fork or a branch. Only the maintainer reviews, approves and merges, and only the maintainer creates tags and releases, and adds names to the app's contributors list. Please do not push to `main`, add dependencies, or touch the release workflow or signing without discussing it in an issue first.

**Releases and versions.** Releases are built only by GitHub Actions from a `vX.Y.Z` tag, on a clean machine, never on a developer's computer. The version comes from the tag. The workflow runs in the protected `release` environment, which holds the signing secrets and waits for the maintainer's approval on every run. Its **Run workflow** button is a dry run: the same build, tests and signature check (as version 0.0.1), the APK kept for a day as a download, nothing published. Actions in the workflows are pinned to commit hashes; GitHub's security alerts tell the maintainer about vulnerable dependencies. `1.0.0` was the first stable release. Since then: patch (`x.y.Z`) for fixes and ordinary improvements, minor (`x.Y.0`) for a really significant change, major (`X.0.0`) for a major change (it need not be a rewrite); the maintainer decides which it is.

**If an AI agent wrote the change,** say so in the PR description and list what it ran (build, unit tests, on-device tests). Agents must follow every rule in this file, must not invent test results, and must never include secrets, keys or personal data (for example a real location in a screenshot).

---

## עברית

תודה על העזרה! זהו לוח שנה עברי קטן ומהיר לאנדרואיד, שנכתב מאפס ("clean room"). כל תרומה טובה מתקבלת בברכה: דיווחי באגים, תיקונים, אפקטים נעימים, בדיקות.

### דרכים לעזור

- **באגים ורעיונות:** פתחו issue. כתבו איזה טלפון, איזו גרסת אנדרואיד ומה עשיתם; צילום מסך עוזר. אפשר בעברית או באנגלית.
- **אפקטים ואנימציות:** שיהיו מהירים (בערך 200–260 מילישניות, קטנות, עם האצה והאטה לפי העקומות ב־`ui/Motion.java`; האפליקציה זעירה וצריכה להרגיש מיידית), עם משכים בקובץ `ui/Motion.java`, ובהתחשבות בהגדרת המערכת "הסר אנימציות".
- **תיקוני קוד:** ראו להלן.

### כללי הפרויקט

- **Clean room.** אין להעתיק קוד, אייקונים או מחרוזות מלוח השנה של סמסונג או מכל אפליקציה אחרת שהרישיון שלה אינו מתיר זאת, ואין להשתמש בקוד מפוענח.
- Java פשוט ו־Views פשוטים של אנדרואיד: בלי AppCompat, Material, Compose או ספריית ממשק אחרת. כדאי להימנע מתלויות חדשות.
- האפליקציה בעברית ותמיד מימין לשמאל. שמרו על הנוסח העברי, על כפתורים גדולים (48dp ומעלה), על ניגודיות גבוהה (חלק מהמשתמשים עם ראייה חלשה) ועל תוויות ל־TalkBack.
- כל מסך עוקב אחרי [DESIGN.md](DESIGN.md): משתמשים ב־`TopBar` לשורות כותרת, ב־`Sheet` לכרטיסים, ובערכים של `ui/Colors.java`, `ui/Type.java` ו־`ui/Motion.java`. כרטיסים הם לתוכן קצר לבחירה או לקריאה; הקלדה ועבודה שלא נשמרה שייכות לעמוד מלא.
- לוגיקה שאינה תלויה באנדרואיד שייכת ל־`calendar/`, `zmanim/` או `events/` עם בדיקות JUnit.
- תאריך היום ושעת היום נשאלים דרך `Today`, לא דרך `LocalDate.now()` או `LocalTime.now()`, כדי שבדיקה תוכל לקבוע את השעון.

### לפני pull request

1. בנו והריצו את בדיקות היחידה והממשק (בלי טלפון): `./gradlew testDebugUnitTest lintDebug assembleDebug` (JDK 17 ומעלה, Android SDK 35). זרימות הממשק הן בדיקות Robolectric ב־`app/src/test/.../ui/`; הרחיבו את `AppDriver`.
2. רק אם שיניתם משהו שמסך אמיתי קובע (פריסה, גופנים, מקלדת, תחושת האנימציה) ויש לכם טלפון: `python tools/e2e/e2e.py` (ראו את ראש הקובץ).
3. שמרו על pull request קטן ועל נושא אחד; תארו מה שיניתם ואיך בדקתם, והוסיפו צילום מסך לשינוי חזותי.

בתרומתכם אתם מסכימים שהעבודה תהיה ברישיון GPL-3.0 כמו שאר הפרויקט.

### הערות למפתחים

- **בדיקות על מכשיר (`tools/e2e/`):** התקינו את בניית ה־debug (`./gradlew installDebug`) והריצו `python tools/e2e/e2e.py` (אפשר `--list`, שמות כמו `t06`, או `--slow`). **הן מוחקות את נתוני אפליקציית ה־debug** (`com.galaxyjewishcalendar.revived.debug`; גרסה רגילה שמותקנת לא נפגעת). כשמחובר יותר ממכשיר אחד, בחרו אחד עם `ANDROID_SERIAL`; אם adb לא נמצא בתיקיית ה־SDK הרגילה של Windows, הגדירו `ADB`. `tools/e2e/screens.py` מצלם מחדש את צילומי ה־README: גם הוא מוחק את הנתונים, דורש Pillow, והחיתוך שלו מתאים לטלפון 1272×2772.
- **תאריך או שעה קבועים (רק בבניית debug):** `adb shell am start -S -n com.galaxyjewishcalendar.revived.debug/com.galaxyjewishcalendar.revived.MainActivity --es fakeDate 2027-06-05T20:30` פותח את האפליקציה כאילו זה הזמן (שעון ירושלים; בלי החלק של `T…`, צהריים). `--ei fakeNowMin 510` קובע רק את קו ה"עכשיו" בכרטיס הזמנים (דקות אחרי חצות).
- **ערכי הבדיקה של הלימוד היומי:** `tools/learning/` כותב אותם מתוך @hebcal/learning (`npm ci && npm run generate`).

### שמירה על תיעוד נכון (לבני אדם ולסוכני בינה מלאכותית)

pull request הוא גמור רק כשהתיעוד תואם את השינוי. באותו PR:

- **למחוק את מה שכבר התקיים.** אם בקובץ הזה או ב־README כתוב שמשהו מבוקש, מתוכנן או "בינתיים" (למשל "אייקון האפליקציה הוא וקטור כללי פשוט; אייקון מקצועי יתקבל בברכה"), עדכנו או מחקו את הטקסט ברגע שהשינוי שלכם מספק אותו.
- **התנהגות השתנתה?** עדכנו את טקסט התכונות והפרטיות, וצלמו מחדש את צילומי המסך ב־`docs/screenshots/` שהשתנו (ירושלים כמקום, אירועים לדוגמה בעברית, בלי מידע אישי ובלי שורת סטטוס).
- **שתי שפות, אמת אחת.** שמרו על התאמה בין `README.md` ל־`README.he.md`, ובין החלק האנגלי והעברי של הקובץ הזה.
- **בדיקות.** הוסיפו או עדכנו בדיקות יחידה וממשק (`app/src/test/`), ובדיקות על מכשיר ב־`tools/e2e/` כשמסך אמיתי חשוב, עבור מה ששיניתם.

**מי מחליט.** כל אחד יכול לפתוח pull request, מ־fork או מענף. רק המתחזק בודק, מאשר וממזג, ורק הוא יוצר תגיות וגרסאות ומוסיף שמות לרשימת התורמים באפליקציה. בבקשה אל תדחפו ל־`main`, אל תוסיפו תלויות ואל תיגעו בתהליך השחרור או בחתימה בלי לדון בכך קודם ב־issue.

**גרסאות ושחרורים.** גרסאות נבנות רק ב־GitHub Actions מתג `vX.Y.Z`, על מכונה נקייה, ולעולם לא במחשב של מפתח. מספר הגרסה בא מהתג. התהליך רץ בסביבה המוגנת `release`, שמחזיקה את סודות החתימה וממתינה לאישור המתחזק בכל ריצה. הכפתור **Run workflow** שלו הוא ריצת ניסיון: אותה בנייה, אותן בדיקות ואותה בדיקת חתימה (כגרסה 0.0.1), ה־APK נשמר ליום אחד להורדה, ושום דבר לא מתפרסם. הפעולות (Actions) בתהליכים מקובעות לגיבוב של קומיט; התראות האבטחה של GitHub מודיעות למתחזק על תלויות פגיעות. `1.0.0` הייתה הגרסה היציבה הראשונה. מאז: תיקון (`x.y.Z`) לתיקונים ולשיפורים רגילים, משנית (`x.Y.0`) לשינוי משמעותי באמת, ראשית (`X.0.0`) לשינוי גדול (לא חייבת להיות כתיבה מחדש); המתחזק מחליט מה מהן.

**אם סוכן בינה מלאכותית כתב את השינוי,** ציינו זאת בתיאור ה־PR ורשמו מה הוא הריץ (בנייה, בדיקות יחידה, בדיקות על מכשיר). סוכנים חייבים לציית לכל כלל בקובץ הזה, אסור להם להמציא תוצאות בדיקה, ואסור שיכללו סודות, מפתחות או מידע אישי (למשל מיקום אמיתי בצילום מסך).
