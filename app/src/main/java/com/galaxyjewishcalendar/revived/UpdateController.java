package com.galaxyjewishcalendar.revived;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.BidiFormatter;
import android.text.TextDirectionHeuristics;
import android.widget.FrameLayout;
import java.util.concurrent.Callable;
import com.galaxyjewishcalendar.revived.ui.ChoiceSheets;
import com.galaxyjewishcalendar.revived.ui.Sheet;
import com.galaxyjewishcalendar.revived.ui.VersionPills;
import com.galaxyjewishcalendar.revived.update.UpdateCheck;

/**
 * The update check: asks GitHub for the latest release when the user presses the button (or, if they chose so, when the app opens, at
 * most once a day), and offers the release page. Nothing is downloaded or installed by the app itself.
 */
final class UpdateController {
    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    private final Activity activity;
    private final Prefs prefs;
    private final ChoiceSheets choices;
    private final Callable<String> fetch;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private String status = "";
    private boolean running;
    private boolean waiting;
    private Runnable onStatus = () -> { };

    UpdateController(Activity a, FrameLayout root, Prefs prefs) { this(a, root, prefs, UpdateCheck::fetchLatest); }

    /** {@code fetch} gives the latest version (null when there is none); the tests pass their own. */
    UpdateController(Activity a, FrameLayout root, Prefs prefs, Callable<String> fetch) {
        activity = a;
        this.fetch = fetch;
        this.prefs = prefs;
        Sheet sheet = new Sheet(a);
        root.addView(sheet, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        choices = new ChoiceSheets(a, sheet);
    }

    void setOnStatus(Runnable r) { onStatus = r; }

    /** The second line of the settings row. */
    String status() { return status.isEmpty() ? "לחצו כדי לבדוק אם יש עדכון" : status; }

    /** A newer version was found by the last check that got an answer. */
    boolean waiting() { return waiting; }

    /** The button: always answers, even about a version the user chose to stay without. */
    void checkNow() { run(true); }

    /** When the app opens: only if the user asked for it, and not more than once a day. */
    void checkOnOpen() {
        if (prefs.updateAuto() && System.currentTimeMillis() - prefs.lastUpdateCheck() >= DAY_MS) run(false);
    }

    private void run(boolean manual) {
        if (running) return;
        running = true;
        prefs.setLastUpdateCheck(System.currentTimeMillis()); // a failed check waits a day too: no retry at every return to the app
        if (manual) { status = "בודק…"; onStatus.run(); }
        new Thread(() -> {
            String latest = null;
            boolean failed = false;
            try { latest = fetch.call(); } catch (Exception e) { failed = true; }
            final String found = latest;
            final boolean error = failed;
            ui.post(() -> done(found, error, manual));
        }, "update-check").start();
    }

    private void done(String latest, boolean failed, boolean manual) {
        running = false;
        String current = installed();
        if (failed) {
            if (manual) status = "אי אפשר לבדוק עכשיו. בדקו את החיבור לאינטרנט";
        } else if (latest == null || !UpdateCheck.isNewer(latest, current)) {
            waiting = false;
            status = "אתם בגרסה האחרונה (" + ltr(current) + ")";
        } else {
            waiting = true;
            status = "יש גרסה חדשה: " + ltr(latest);
            if (manual || !latest.equals(prefs.skippedVersion())) offer(latest, current);
        }
        onStatus.run();
    }

    private void offer(String latest, String current) {
        choices.confirm3("גרסה חדשה זמינה", VersionPills.build(activity, current, latest),
                "ההורדה מתחילה בדפדפן. אחריה פותחים את הקובץ ומתקינים מעל הישן, בלי לאבד נתונים.",
                "הורדה עכשיו", () -> open(UpdateCheck.apkUrl(latest)),
                "הזכר לי מאוחר יותר", null,
                "להישאר בגרסה הנוכחית", () -> prefs.setSkippedVersion(latest));
    }

    private void open(String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (android.content.ActivityNotFoundException e) {
            status = "לא נמצא דפדפן לפתיחת הדף";
            onStatus.run();
        }
    }

    private String installed() {
        try { return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
    }

    private static String ltr(String v) { return BidiFormatter.getInstance(true).unicodeWrap(v, TextDirectionHeuristics.LTR); }
}
