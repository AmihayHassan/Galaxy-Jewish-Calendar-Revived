package com.galaxyjewishcalendar.revived.update;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.json.JSONException;
import org.json.JSONObject;

/** Asks GitHub which release is the latest and compares it with the installed version. Nothing else is sent or read. */
public final class UpdateCheck {
    private UpdateCheck() {}

    private static final String REPO = "AmihayHassan/Galaxy-Jewish-Calendar-Revived";
    private static final String LATEST = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final Pattern VERSION = Pattern.compile("\\d{1,4}(\\.\\d{1,4}){1,3}");
    private static final int TIMEOUT_MS = 8000, MAX_BYTES = 256 * 1024;

    /** "v0.1.2" or "0.1.2" gives "0.1.2"; null when the text is not a plain version number (nothing from the answer is ever used as a link). */
    static String versionOf(String tag) {
        if (tag == null) return null;
        String v = tag.startsWith("v") ? tag.substring(1) : tag;
        return VERSION.matcher(v).matches() ? v : null;
    }

    /** True when {@code latest} is a higher version than {@code current}; a suffix on the installed one ("0.1.1-debug") is ignored. */
    public static boolean isNewer(String latest, String current) {
        String l = versionOf(latest), c = current == null ? null : versionOf(current.replaceAll("[^0-9.].*$", ""));
        if (l == null || c == null) return false;
        String[] a = l.split("\\."), b = c.split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? Integer.parseInt(a[i]) : 0, y = i < b.length ? Integer.parseInt(b[i]) : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    public static String repoUrl() { return "https://github.com/" + REPO; }

    /** The APK of a release (the name the release workflow gives it), built here from the version number. */
    public static String apkUrl(String version) { return "https://github.com/" + REPO + "/releases/download/v" + version + "/galaxy-jewish-calendar-" + version + ".apk"; }

    /** The version of the latest published release in GitHub's answer; null for a draft, a pre-release or an answer with no plain version. */
    static String latestVersion(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        if (o.optBoolean("draft") || o.optBoolean("prerelease")) return null;
        return versionOf(o.optString("tag_name", null));
    }

    /** Tests only: no request is made and the check fails, so a test never reaches GitHub. */
    public static boolean offline;

    /** Asks GitHub (blocking: call it off the main thread). Null when there is no usable release. */
    public static String fetchLatest() throws IOException, JSONException {
        if (offline) throw new IOException("offline");
        HttpURLConnection c = (HttpURLConnection) new URL(LATEST).openConnection();
        try {
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", "GalaxyJewishCalendarRevived");
            if (c.getResponseCode() != 200) throw new IOException("GitHub answered " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) {
                    out.write(buf, 0, n);
                    if (out.size() > MAX_BYTES) throw new IOException("answer too long");
                }
                return latestVersion(out.toString(StandardCharsets.UTF_8.name()));
            }
        } finally {
            c.disconnect();
        }
    }
}
