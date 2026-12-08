package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertTrue;

import android.view.View;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** e2e t24 (large font) and t91 (random taps) on the JVM. */
@RunWith(RobolectricTestRunner.class)
public class AppStressTest extends AppDriver {

    @Test public void t24_large_font_save_button_on_screen() {
        RuntimeEnvironment.setFontScale(1.5f);
        launch();
        tap("אירוע חדש");
        View save = need("שמירה", true, 0);
        int[] p = new int[2];
        save.getLocationOnScreen(p);
        View decor = activity.getWindow().getDecorView();
        assertTrue("Save button off screen at 150% font: " + p[0] + "," + p[1] + " " + save.getWidth() + "x" + save.getHeight(),
                p[0] >= 0 && p[0] + save.getWidth() <= decor.getWidth() && p[1] > 0 && p[1] + save.getHeight() <= decor.getHeight());
    }

    /** Seeded random taps, drags and back presses; any crash fails the test. */
    @Test public void t91_random_taps() {
        launch();
        Random rnd = new Random(7);
        for (int i = 0; i < 300; i++) {
            if (activity.isFinishing()) launch();
            List<View> clickable = new ArrayList<>();
            for (View v : screen()) if (v.isClickable() && v.getWidth() > 0) clickable.add(v);
            double r = rnd.nextDouble();
            if (r < 0.7 && !clickable.isEmpty()) {
                tapView(clickable.get(rnd.nextInt(clickable.size())));
            } else if (r < 0.9) {
                View v = activity.getWindow().getDecorView();
                float x = rnd.nextInt(v.getWidth()), y = rnd.nextInt(v.getHeight());
                drag(v, x, y, rnd.nextInt(v.getWidth()), rnd.nextInt(v.getHeight()), 5, 150);
            } else {
                back();
            }
        }
    }
}
