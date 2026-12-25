package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** The "times of day" card: the now line (also late in the evening), its minute tick, and closing it by pulling down. */
@RunWith(RobolectricTestRunner.class)
public class TimesSheetTest extends AppDriver {
    private void open(int fakeNowMin) {
        launch(fakeNowMin < 0 ? new Intent() : new Intent().putExtra("fakeNowMin", fakeNowMin));
        tapExact("זמני היום");
        idle();
    }

    private <T extends View> T first(Class<T> type) {
        List<View> out = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), out);
        for (View v : out) if (type.isInstance(v) && v.isShown()) return type.cast(v);
        throw new AssertionError("no " + type.getSimpleName());
    }

    /** The times card whether or not it is on show (it is the first sheet in the window; the events one comes later). */
    private Sheet timesSheet() {
        List<View> out = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), out);
        for (View v : out) if (v instanceof Sheet) return (Sheet) v;
        throw new AssertionError("no sheet");
    }

    private Sheet sheet() { return timesSheet(); }

    private View nowLine() {
        for (View v : findAll("עכשיו, ", false)) return v;
        throw new AssertionError("no now line\n" + dump());
    }

    private static int top(View v, View root) {
        int[] a = new int[2], b = new int[2];
        v.getLocationInWindow(a);
        root.getLocationInWindow(b);
        return a[1] - b[1];
    }

    @Test public void aHolidayIsNamedAboveTheDateAndAPlainDayHasNoSuchLine() {
        com.galaxyjewishcalendar.revived.Today.use(java.time.Clock.fixed(java.time.Instant.parse("2026-09-28T09:00:00Z"), java.time.ZoneId.of("Asia/Jerusalem"))); // Chol HaMoed Sukkot
        open(-1);
        assertEquals("the holiday is named on the card", 1, findAll("חול המועד סוכות", false).size());
        com.galaxyjewishcalendar.revived.Today.use(java.time.Clock.fixed(java.time.Instant.parse("2026-12-21T09:00:00Z"), java.time.ZoneId.of("Asia/Jerusalem"))); // an ordinary Monday
        open(-1);
        assertTrue("a plain day shows no name line", first(Sheet.class) != null && findAll("חול המועד", false).isEmpty());
    }

    @Test public void aFastDayShowsWhenItStartsAndEndsUnderItsName() {
        com.galaxyjewishcalendar.revived.Today.use(java.time.Clock.fixed(java.time.Instant.parse("2026-09-14T09:00:00Z"), java.time.ZoneId.of("Asia/Jerusalem"))); // צום גדליה
        open(-1);
        assertEquals(1, findAll("כניסת הצום", false).size());
        com.galaxyjewishcalendar.revived.Today.use(java.time.Clock.fixed(java.time.Instant.parse("2026-12-21T09:00:00Z"), java.time.ZoneId.of("Asia/Jerusalem")));
        open(-1);
        assertTrue("no such line on a plain day", findAll("כניסת הצום", false).isEmpty());
    }

    @Test public void candlesAndHavdalahAreInTheHeaderNotInTheList() {
        com.galaxyjewishcalendar.revived.Today.use(java.time.Clock.fixed(java.time.Instant.parse("2026-12-25T09:00:00Z"), java.time.ZoneId.of("Asia/Jerusalem"))); // a Friday
        open(-1);
        assertEquals("candle lighting is said once, on the top line", 1, findAll("כניסת שבת", false).size());
        assertTrue("no list row for it", findAll("הדלקת נרות", false).isEmpty());
        com.galaxyjewishcalendar.revived.Today.use(java.time.Clock.fixed(java.time.Instant.parse("2026-12-26T09:00:00Z"), java.time.ZoneId.of("Asia/Jerusalem"))); // Shabbat
        open(-1);
        assertEquals("and so is its end", 1, findAll("צאת שבת", false).size());
        assertTrue("the stars-out row is not relabelled", findAll("הבדלה", false).isEmpty());
    }

    @Test public void lateEveningStillShowsTheNowLineBeforeMidnight() {
        open(20 * 60); // after the last real time of the day: this is the case that used to show no line at all
        View now = nowLine();
        assertTrue(desc(now), desc(now).equals("עכשיו, 20:00"));
        ViewGroup list = (ViewGroup) now.getParent();
        View midnight = findAll("חצות הלילה", false).get(0);
        while (midnight.getParent() != list) midnight = (View) midnight.getParent();
        assertTrue("midnight row is below the now line", list.indexOfChild(now) < list.indexOfChild(midnight));
    }

    @Test public void betweenMidnightOfTheDayAndTheClockMidnightTheLineGoesLast() {
        open(23 * 60 + 55); // after the halachic midnight (about 23:33 in winter), the last row: nothing is "later" any more
        View now = nowLine();
        ViewGroup list = (ViewGroup) now.getParent();
        assertEquals("the line is the last thing in the list", list.getChildCount() - 1, list.indexOfChild(now));
    }

    @Test public void inSummerMidnightFallsAfterTheClockTurnsButStillEndsTheDay() {
        List<com.galaxyjewishcalendar.revived.zmanim.ZmanimRows.Row> rows = com.galaxyjewishcalendar.revived.zmanim.ZmanimRows.of(java.time.LocalDate.of(2026, 6, 21),
                new com.kosherjava.zmanim.util.GeoLocation("Tel Aviv", 32.0853, 34.7818, 20, java.time.ZoneId.of("Asia/Jerusalem")));
        com.galaxyjewishcalendar.revived.zmanim.ZmanimRows.Row last = rows.get(rows.size() - 1);
        assertTrue("on the clock it is after 00:00 (" + last.minutes + ")", last.minutes < 360);
        assertTrue("but it counts as the end of the day", TimesScreen.eff(last) > 22 * 60);
    }

    @Test public void saysWhichMethodTheTimesFollow() {
        open(12 * 60);
        assertTrue(dump(), has("חישוב לפי שיטת אור החיים"));
    }

    /** The details block of the place card (one TalkBack stop, described in full words): its view, on show or not. */
    private View details() {
        List<View> out = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), out);
        for (View v : out) if (v instanceof ViewGroup && v.isFocusable() && v.getContentDescription() != null && v.getContentDescription().toString().startsWith("קו רוחב")) return v;
        throw new AssertionError("no details block");
    }

    /** Every TextView in the window, also those hidden from TalkBack (the cells read as one block through the details description). */
    private String allText() {
        List<View> out = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), out);
        StringBuilder b = new StringBuilder();
        for (View v : out) if (v instanceof android.widget.TextView && v.isShown()) b.append(((android.widget.TextView) v).getText()).append('\n');
        return b.toString();
    }

    private void motionOn() throws Exception { android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f); }

    @Test public void placeCardStartsCollapsedAndOpensOnATap() {
        open(12 * 60);
        assertTrue("the row is there\n" + dump(), !findAll("מיקום: ", false).isEmpty());
        assertTrue("and says it is collapsed\n" + dump(), has(", מכווץ"));
        assertFalse("details hidden\n" + allText(), details().isShown());
        assertFalse(allText(), allText().contains("קו רוחב"));
        tap("מיקום: ");
        assertTrue("opened\n" + allText(), details().isShown());
        String d = allText() + dump();
        for (String label : new String[] {"קו רוחב", "קו אורך", "גובה"}) assertTrue(label + "\n" + d, d.contains(label));
        assertTrue("and says it is open\n" + dump(), has(", מורחב"));
        assertTrue("two coordinates in degrees\n" + d, d.split("°", -1).length - 1 >= 2);
        assertTrue("elevation in metres\n" + d, d.contains("\u00A0מ׳"));
        assertTrue("latitude letter\n" + d, d.contains("°\u00A0צ׳") || d.contains("°\u00A0ד׳"));
        assertTrue("longitude letters\n" + d, d.contains("°\u00A0מז׳") || d.contains("°\u00A0מע׳"));
        assertTrue("TalkBack gets the full words\n" + d, d.contains("מעלות צפון") && d.contains("מעלות מזרח"));
        tap("מיקום: ");
        assertFalse("closed again\n" + allText(), details().isShown());
    }

    /** The tops (in the window) of the three cells' labels, in the order latitude, longitude, elevation; the card must be open. */
    private int[] cellTops() {
        List<View> out = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), out);
        int[] tops = new int[3];
        String[] labels = {"קו רוחב", "קו אורך", "גובה"};
        for (int i = 0; i < 3; i++) {
            for (View v : out) if (v instanceof android.widget.TextView && v.isShown() && ((android.widget.TextView) v).getText().toString().equals(labels[i])) tops[i] = top(v, sheet());
        }
        return tops;
    }

    @Test public void atNormalFontTheThreeCellsShareOneRow() {
        open(12 * 60);
        tap("מיקום: ");
        int[] tops = cellTops();
        assertTrue("one row, tops " + java.util.Arrays.toString(tops), tops[0] == tops[1] && tops[1] == tops[2]);
    }

    @Test public void atABigFontTheCellsStackInsteadOfSqueezing() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.3f);
        open(12 * 60);
        tap("מיקום: ");
        int[] tops = cellTops();
        assertTrue("stacked, tops " + java.util.Arrays.toString(tops), tops[0] < tops[1] && tops[1] < tops[2]);
    }

    @Test public void placeCardOpensSmoothlyNotAllAtOnce() throws Exception {
        open(12 * 60);
        motionOn();
        need("מיקום: ").performClick(); // no idle: the motion has only just started
        View details = details();
        assertTrue("on its way in, was alpha " + details.getAlpha(), details.getVisibility() == View.VISIBLE && details.getAlpha() < 0.5f);
        advance(600);
        assertEquals(1f, details.getAlpha(), 0.01f);
        assertEquals(ViewGroup.LayoutParams.WRAP_CONTENT, details.getLayoutParams().height);
        need("מיקום: ").performClick();
        advance(600);
        assertEquals("closed at the end", View.GONE, details.getVisibility());
    }

    @Test public void methodLineIsTheTitlesSubtitle() {
        open(12 * 60);
        android.widget.TextView method = null;
        for (View v : findAll("חישוב לפי שיטת אור החיים", false)) if (v instanceof android.widget.TextView && v.isShown()) method = (android.widget.TextView) v;
        assertTrue("the method line is on show\n" + dump(), method != null);
        assertEquals("centred", android.view.Gravity.CENTER, method.getGravity());
        assertTrue("fixed in the header, so it stays under the title when the list scrolls", method.getParent() == sheet().header());
        View title = need("זמני היום", false, 0);
        assertTrue("right under the title: " + top(method, sheet()) + " vs " + top(title, sheet()), top(method, sheet()) > top(title, sheet()) && top(method, sheet()) - top(title, sheet()) < Ui.dpi(activity, 40));
    }

    @Test public void midDayPutsTheLineBetweenPassedAndComingTimes() {
        open(12 * 60);
        ViewGroup list = (ViewGroup) nowLine().getParent();
        int i = list.indexOfChild(nowLine());
        assertTrue("some times above it", i > 2);
        assertTrue("some times below it", list.getChildCount() - i > 3);
    }

    @Test public void opensScrolledToTheNowLine() {
        open(20 * 60);
        ScrollView sv = first(ScrollView.class);
        assertTrue("scrolled down to now, was " + sv.getScrollY(), sv.getScrollY() > 0);
        assertTrue("the now line is on screen", top(nowLine(), sheet()) > 0 && top(nowLine(), sheet()) < sheet().getHeight());
    }

    @Test public void noNowLineOnAnotherDay() {
        launch();
        tapExact("חודש קדימה");
        tapExact("זמני היום");
        idle();
        assertFalse(has("עכשיו, "));
    }

    /** The JVM clock cannot be moved by the test looper, so the screen's debug "pretend it is" time is changed instead; the tick must pick it up. */
    private void pretend(int minutes) throws Exception {
        java.lang.reflect.Field f = activity.getClass().getDeclaredField("times");
        f.setAccessible(true);
        ((TimesScreen) f.get(activity)).fakeNow = java.time.LocalTime.of(minutes / 60, minutes % 60);
    }

    @Test public void nowLineMovesWithTheClock() throws Exception {
        open(23 * 60 + 32);
        assertEquals("עכשיו, 23:32", desc(nowLine()));
        int y = top(nowLine(), sheet());
        pretend(23 * 60 + 33);
        advance(61_000);
        assertEquals("the line shows the new minute", "עכשיו, 23:33", desc(nowLine()));
        assertEquals("the page does not jump while the time moves", y, top(nowLine(), sheet()), 3);
    }

    @Test public void passedRowsDimAsTheClockMoves() throws Exception {
        open(12 * 60);
        ViewGroup list = (ViewGroup) nowLine().getParent();
        int dimmedBefore = 0;
        for (int i = 0; i < list.getChildCount(); i++) if (list.getChildAt(i).getAlpha() < 1f) dimmedBefore++;
        pretend(18 * 60);
        advance(61_000);
        list = (ViewGroup) nowLine().getParent();
        int dimmedAfter = 0;
        for (int i = 0; i < list.getChildCount(); i++) if (list.getChildAt(i).getAlpha() < 1f) dimmedAfter++;
        assertTrue("more rows are in the past at 18:00 than at 12:00: " + dimmedBefore + " -> " + dimmedAfter, dimmedAfter > dimmedBefore);
    }

    @Test public void tickStopsWhenTheCardIsClosed() {
        open(-1);
        back();
        advance(130_000);
        assertFalse("closed card is not rebuilt", sheet().isShowing());
    }

    @Test public void closeButtonAndBackClose() {
        open(12 * 60);
        tapExact("סגירה");
        // the scrim's own description is also "סגירה": either way the card is gone
        assertFalse(sheet().isShowing());
        tapExact("זמני היום");
        idle();
        assertTrue(sheet().isShowing());
        back();
        assertFalse(sheet().isShowing());
    }

    @Test public void pullingTheTitleDownClosesEvenWhenTheListIsScrolled() {
        open(20 * 60);
        assertTrue(first(ScrollView.class).getScrollY() > 0);
        Sheet sheet = sheet();
        View title = need("זמני היום", true, 0);
        float x = sheet.getWidth() / 2f, y = top(title, sheet) + title.getHeight() / 2f;
        drag(sheet, x, y, x, y + 20, 4, 100);
        assertTrue("a small pull springs back", sheet.isShowing());
        drag(sheet, x, y, x, y + 700, 6, 150);
        assertFalse("a long pull on the title closes it", sheet.isShowing());
    }

    @Test public void pullingTheScrolledListScrollsInsteadOfClosing() {
        open(20 * 60);
        Sheet sheet = sheet();
        ScrollView sv = first(ScrollView.class);
        int before = sv.getScrollY();
        float x = sheet.getWidth() / 2f, y = sheet.getHeight() * 0.4f;
        drag(sheet, x, y, x, y + 400, 6, 200);
        assertTrue("still open", sheet.isShowing());
        assertTrue("the list moved back up, from " + before + " to " + sv.getScrollY(), sv.getScrollY() < before);
    }
}
