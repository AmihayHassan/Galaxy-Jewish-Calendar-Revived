# Security policy · מדיניות אבטחה

**English** | [עברית](#עברית)

## Supported versions

Only the latest release gets fixes.

## Reporting a vulnerability

Please do not open a public issue for a security problem. Use GitHub's private reporting instead: open the **Security** tab of this repository, choose **Report a vulnerability**, and describe what you found, the Android version and how to reproduce it. This is a one-person project, so replies are on a best-effort basis; a fix ships as a new release.

What counts: anything that lets another app or person read or change the app's data, trigger notifications or alarms they should not, run code, or tamper with the release APK or its signature. The app has no account and no server; it goes online only for the update check (a request to the GitHub releases API when you press the button or, if you chose so, at most once a day when the app opens) and to load the GitHub profile pictures shown in Settings (kept for a week).

Release APKs are built only by GitHub Actions from a version tag and come with a `SHA256SUMS.txt` file.

## Checking a download

1. **Checksum.** Put the APK and `SHA256SUMS.txt` in one folder. Linux and macOS: `sha256sum -c SHA256SUMS.txt`. Windows PowerShell: `Get-FileHash galaxy-jewish-calendar-<version>.apk` and compare the result with the same line in `SHA256SUMS.txt` (use the file name of your version).
2. **GitHub's record.** Releases are immutable, and GitHub signs a record of each one. With the [GitHub CLI](https://cli.github.com/): `gh release verify v<version> --repo AmihayHassan/Galaxy-Jewish-Calendar-Revived` checks the release, and `gh release verify-asset v<version> galaxy-jewish-calendar-<version>.apk --repo AmihayHassan/Galaxy-Jewish-Calendar-Revived` checks your downloaded file against it.
3. **Signing key.** Every release is signed with the same key, so Android refuses an update signed by anyone else. To see the key's fingerprint: `apksigner verify --print-certs galaxy-jewish-calendar-<version>.apk` (from the Android SDK build tools); the SHA-256 digest must be `645ea2d505d8f602e6bff622e19c29f41bac6e15502781c46ab49d8797c926f8`.

---

## עברית

### גרסאות נתמכות

רק הגרסה האחרונה מקבלת תיקונים.

### דיווח על פגיעות

אנא אל תפתחו issue ציבורי על בעיית אבטחה. השתמשו בדיווח הפרטי של GitHub: בלשונית **Security** של המאגר בחרו **Report a vulnerability** וכתבו מה מצאתם, באיזו גרסת אנדרואיד ואיך משחזרים. זה פרויקט של אדם אחד, ולכן התגובה היא ככל האפשר; תיקון יוצא כגרסה חדשה.

מה נחשב: כל דבר שמאפשר לאפליקציה או לאדם אחר לקרוא או לשנות את נתוני האפליקציה, להפעיל התראות או שעוני עצר שלא אמורים לפעול, להריץ קוד, או לשבש את ה־APK של הגרסה או את החתימה שלו. באפליקציה אין חשבון ושרת, והיא יוצאת לרשת רק לבדיקת העדכון (בקשה ל־API של הגרסאות ב־GitHub כשלוחצים על הכפתור או, אם בחרתם כך, פעם ביום לכל היותר כשהאפליקציה נפתחת) ולטעינת תמונות הפרופיל ב־GitHub שמוצגות בהגדרות (נשמרות לשבוע).

ה־APK של כל גרסה נבנה רק ב־GitHub Actions מתג גרסה ומגיע עם קובץ `SHA256SUMS.txt`.

### בדיקת קובץ שהורדתם

1. **סכום ביקורת.** שימו את ה־APK ואת `SHA256SUMS.txt` באותה תיקייה. בלינוקס ובמק: `sha256sum -c SHA256SUMS.txt`. ב־Windows PowerShell: `Get-FileHash galaxy-jewish-calendar-<version>.apk` והשוו את התוצאה לשורה המתאימה ב־`SHA256SUMS.txt` (בשם הקובץ של הגרסה שלכם).
2. **הרישום של GitHub.** הגרסאות בלתי ניתנות לשינוי, ו־GitHub חותם רישום של כל אחת. עם [GitHub CLI](https://cli.github.com/): הפקודה `gh release verify v<version> --repo AmihayHassan/Galaxy-Jewish-Calendar-Revived` בודקת את הגרסה, והפקודה `gh release verify-asset v<version> galaxy-jewish-calendar-<version>.apk --repo AmihayHassan/Galaxy-Jewish-Calendar-Revived` בודקת את הקובץ שהורדתם מולו.
3. **מפתח החתימה.** כל הגרסאות חתומות באותו מפתח, ולכן אנדרואיד מסרב לעדכון שנחתם בידי אחר. כדי לראות את טביעת המפתח: `apksigner verify --print-certs galaxy-jewish-calendar-<version>.apk` (מכלי הבנייה של ה־Android SDK); ה־SHA-256 digest חייב להיות `645ea2d505d8f602e6bff622e19c29f41bac6e15502781c46ab49d8797c926f8`.
