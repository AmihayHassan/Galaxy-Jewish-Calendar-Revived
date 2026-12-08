package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.ComponentName;
import android.content.pm.ActivityInfo;
import com.galaxyjewishcalendar.revived.MainActivity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** Phones are locked to portrait by the manifest; a screen 600 dp wide or more (tablet, unfolded foldable) is let go by MainActivity. */
@RunWith(RobolectricTestRunner.class)
public class OrientationTest {
    @Test public void theManifestLocksPortrait() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication();
        ActivityInfo info = c.getPackageManager().getActivityInfo(new ComponentName(c, MainActivity.class), 0);
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, info.screenOrientation);
    }

    @Test public void onlyWideScreensMayRotate() {
        assertFalse(MainActivity.mayRotate(360)); // a phone
        assertFalse(MainActivity.mayRotate(411)); // a big phone
        assertFalse(MainActivity.mayRotate(599));
        assertTrue(MainActivity.mayRotate(600));  // the usual tablet limit
        assertTrue(MainActivity.mayRotate(840));  // an unfolded foldable
    }
}
