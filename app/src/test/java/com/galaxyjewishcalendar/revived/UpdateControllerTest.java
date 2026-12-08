package com.galaxyjewishcalendar.revived;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.IOException;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** When the update check runs, and when it stays quiet: at most once a day, only if chosen, never nagging about a version the user stays on. */
@RunWith(RobolectricTestRunner.class)
public class UpdateControllerTest {
    private static final String NEWER = "99.0.0";
    private static final String STAY = "להישאר בגרסה הנוכחית";

    private Activity activity;
    private FrameLayout root;
    private Prefs prefs;
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicInteger finished = new AtomicInteger(); // the controller reports each status change on the main thread

    @Before public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        root = new FrameLayout(activity);
        activity.setContentView(root);
        prefs = new Prefs(RuntimeEnvironment.getApplication());
    }

    private UpdateController controller(Callable<String> answer) {
        UpdateController c = new UpdateController(activity, root, prefs, () -> { calls.incrementAndGet(); return answer.call(); });
        c.setOnStatus(finished::incrementAndGet);
        return c;
    }

    /** Lets the background thread answer and the main thread take the answer. */
    private void waitForStatusChanges(int n) throws Exception {
        for (int i = 0; i < 200 && finished.get() < n; i++) { Thread.sleep(10); shadowOf(Looper.getMainLooper()).idle(); }
        assertEquals("the check never finished", n, finished.get());
    }

    private View shown(String text) { return find(root, text); }

    private static View find(View v, String text) {
        if (v.isShown() && v instanceof TextView && text.contentEquals(((TextView) v).getText())) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View f = find(((ViewGroup) v).getChildAt(i), text); if (f != null) return f; }
        return null;
    }

    @Test public void nothingIsAskedWhenAutomaticIsOff() {
        controller(() -> NEWER).checkOnOpen();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(0, calls.get());
    }

    @Test public void automaticAsksOncePerDay() throws Exception {
        prefs.setUpdateAuto(true);
        UpdateController c = controller(() -> NEWER);
        c.checkOnOpen();
        waitForStatusChanges(1);
        c.checkOnOpen(); // back in the app a minute later
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, calls.get());
        prefs.setLastUpdateCheck(System.currentTimeMillis() - 25L * 60 * 60 * 1000);
        c.checkOnOpen();
        waitForStatusChanges(2);
        assertEquals(2, calls.get());
    }

    @Test public void aFailedAutomaticCheckAlsoWaitsADay() throws Exception {
        prefs.setUpdateAuto(true);
        UpdateController c = controller(() -> { throw new IOException("offline"); });
        c.checkOnOpen();
        waitForStatusChanges(1);
        c.checkOnOpen();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, calls.get());
    }

    @Test public void aVersionTheUserStaysOnIsNotOfferedAutomaticallyButTheButtonStillShowsIt() throws Exception {
        prefs.setSkippedVersion(NEWER);
        prefs.setUpdateAuto(true);
        UpdateController c = controller(() -> NEWER);
        c.checkOnOpen();
        waitForStatusChanges(1);
        assertNull("offered a version the user chose to stay without", shown(STAY));
        c.checkNow();
        waitForStatusChanges(3); // "checking…", then the answer
        assertNotNull("the button must still offer it", shown(STAY));
    }

    @Test public void stayingOnThisVersionIsRemembered() throws Exception {
        UpdateController c = controller(() -> NEWER);
        c.checkNow();
        waitForStatusChanges(2);
        shown(STAY).performClick();
        assertEquals(NEWER, prefs.skippedVersion());
    }

    @Test public void theDialogShowsInstalledAndAvailableAsPills() throws Exception {
        UpdateController c = controller(() -> NEWER);
        c.checkNow();
        waitForStatusChanges(2);
        assertNotNull(shown("מותקנת"));
        assertNotNull(shown("זמינה"));
        assertNotNull("the new version as its own pill", shown(NEWER));
    }

    @Test public void noNewerVersionMeansNoDialog() throws Exception {
        UpdateController c = controller(() -> "0.0.1");
        c.checkNow();
        waitForStatusChanges(2);
        assertNull(shown(STAY));
        assertTrue(c.status(), c.status().contains("אתם בגרסה האחרונה"));
    }
}
