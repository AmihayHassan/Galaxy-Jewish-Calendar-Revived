package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.os.Looper;
import android.widget.ImageView;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import com.galaxyjewishcalendar.revived.update.UpdateCheck;

/** A profile picture comes from the cache when it is there, and a view with no picture (offline, or a bad login) stays empty so the initials show. */
@RunWith(RobolectricTestRunner.class)
public class AvatarLoaderTest {
    private final Application app = RuntimeEnvironment.getApplication();

    @Before public void noNetwork() { UpdateCheck.offline = true; }
    @After public void network() { UpdateCheck.offline = false; }

    /** A view on a screen: a view that is not attached keeps what is posted to it until it is. */
    private ImageView shown() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        ImageView v = new ImageView(a);
        a.setContentView(v);
        return v;
    }

    private void waitFor(ImageView v, boolean shown) throws InterruptedException {
        for (int i = 0; i < 100 && (v.getDrawable() != null) != shown; i++) {
            Thread.sleep(20);
            shadowOf(Looper.getMainLooper()).idle();
        }
    }

    @Test public void aCachedPictureIsShownWithoutTheNetwork() throws Exception {
        File dir = new File(app.getCacheDir(), "avatars");
        dir.mkdirs();
        Bitmap b = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
        try (FileOutputStream out = new FileOutputStream(new File(dir, "cached-user.img"))) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
        ImageView v = shown();
        AvatarLoader.into(v, "cached-user");
        waitFor(v, true);
        assertNotNull("the cached picture is shown", v.getDrawable());
    }

    @Test public void aPictureAlreadyLoadedIsShownAtOnceWhenTheScreenIsBuiltAgain() throws Exception {
        File dir = new File(app.getCacheDir(), "avatars");
        dir.mkdirs();
        Bitmap b = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
        try (FileOutputStream out = new FileOutputStream(new File(dir, "again-user.img"))) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
        ImageView first = shown();
        AvatarLoader.into(first, "again-user");
        waitFor(first, true);
        assertTrue(new File(dir, "again-user.img").delete()); // the memory copy is what answers now, not the file
        ImageView second = shown();
        AvatarLoader.into(second, "again-user");
        assertNotNull("no waiting, no blink of the initials", second.getDrawable());
    }

    @Test public void noPictureOfflineWithNoCachedCopy() throws Exception {
        ImageView offline = shown();
        AvatarLoader.into(offline, "never-cached");
        waitFor(offline, true);
        assertNull("offline with no copy: nothing shown", offline.getDrawable());
    }

    @Test public void onlyAPlainLoginGoesIntoTheAddressAndTheFileName() {
        assertTrue(AvatarLoader.validLogin("Amihay-Hassan2"));
        for (String bad : new String[] {"x/../y", "a b", "a.png", "", "a?b"}) assertFalse(bad, AvatarLoader.validLogin(bad));
    }
}
