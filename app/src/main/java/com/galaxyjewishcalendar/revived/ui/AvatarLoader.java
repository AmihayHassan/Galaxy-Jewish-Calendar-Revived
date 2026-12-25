package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;
import com.galaxyjewishcalendar.revived.update.UpdateCheck;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Puts a GitHub user's profile picture into a view, so the app itself carries no photos. The picture is kept in the app's cache and asked
 * for again at most once a week, and the decoded picture is kept in memory; until it arrives, and when there is no network, the view shows nothing and the initials under it stay.
 */
final class AvatarLoader {
    private AvatarLoader() {}

    private static final long MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000;
    private static final int TIMEOUT_MS = 8000, MAX_BYTES = 200 * 1024, SIZE_PX = 192;
    /** The decoded pictures, so a screen that is built again (the Settings list) shows its picture at once instead of the initials for a few frames. */
    private static final LruCache<String, Bitmap> DECODED = new LruCache<>(12);
    private static final Executor WORKER = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "avatars"); t.setDaemon(true); return t; });

    /** {@code login} must be a plain GitHub login (letters, digits, hyphens): it goes into the address and the file name. */
    static boolean validLogin(String login) { return login.matches("[A-Za-z0-9-]+"); }

    static void into(ImageView view, String login) {
        if (!validLogin(login)) return;
        Bitmap known = DECODED.get(login);
        if (known != null) { view.setImageBitmap(known); return; }
        boolean offline = UpdateCheck.offline; // read here: a queued task must not see the flag a test has reset since

        Context app = view.getContext().getApplicationContext();
        File file = new File(new File(app.getCacheDir(), "avatars"), login + ".img");
        WORKER.execute(() -> {
            try {
                boolean fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < MAX_AGE_MS;
                if (!fresh && !offline) download(login, file); // on failure the older copy, if any, is still used
                Bitmap b = file.exists() ? BitmapFactory.decodeFile(file.getPath()) : null;
                if (b != null) {
                    DECODED.put(login, b);
                    view.post(() -> view.setImageBitmap(b));
                }
            } catch (RuntimeException | OutOfMemoryError e) {
                // a picture that cannot be decoded: the initials stay
            }
        });
    }

    private static void download(String login, File file) {
        File tmp = new File(file.getPath() + ".tmp");
        HttpURLConnection c = null;
        try {
            //noinspection ResultOfMethodCallIgnored
            file.getParentFile().mkdirs();
            c = (HttpURLConnection) new URL("https://github.com/" + login + ".png?size=" + SIZE_PX).openConnection();
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            c.setRequestProperty("User-Agent", "GalaxyJewishCalendarRevived");
            if (c.getResponseCode() != 200) return;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX_BYTES) return; // not a profile picture
                }
            }
            byte[] bytes = out.toByteArray();
            if (BitmapFactory.decodeByteArray(bytes, 0, bytes.length) == null) return; // only a real image is kept
            try (FileOutputStream f = new FileOutputStream(tmp)) { f.write(bytes); }
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(file);
        } catch (IOException e) {
            // offline or slow: the initials stay
        } finally {
            if (c != null) c.disconnect();
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
    }
}
