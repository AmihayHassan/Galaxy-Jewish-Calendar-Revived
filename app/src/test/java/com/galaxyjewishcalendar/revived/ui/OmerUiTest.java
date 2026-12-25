package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Intent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.MainActivity;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderStore;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** The Omer: a wheat and the day's number in the corner of the home card, and a row in the times sheet, a card of its own with the two reminders. */
@RunWith(RobolectricTestRunner.class)
public class OmerUiTest extends AppDriver {
    private static void today(String utc) { Today.use(Clock.fixed(Instant.parse(utc), ZoneId.of("Asia/Jerusalem"))); }

    private HomeScreen home() {
        for (View v : screen()) if (v instanceof HomeScreen) return (HomeScreen) v;
        throw new AssertionError("no home");
    }

    private boolean shows(View root, String text) {
        List<View> all = new ArrayList<>();
        walk(root, all);
        for (View v : all) if (v instanceof TextView && v.isShown() && text(v).equals(text)) return true;
        return false;
    }

    private boolean badgeShown(HomeScreen h) {
        List<View> all = new ArrayList<>();
        walk(h, all);
        for (View v : all) if (v instanceof OmerBadge) return v.getVisibility() == View.VISIBLE;
        throw new AssertionError("no badge");
    }

    /** The digits the badge shows, as they read. */
    private String badgeNumber(HomeScreen h) {
        List<View> all = new ArrayList<>(), digits = new ArrayList<>();
        walk(h, all);
        for (View v : all) if (v instanceof OmerBadge) walk(v, digits);
        StringBuilder n = new StringBuilder();
        for (View v : digits) if (v instanceof SlideLabel) n.append(((SlideLabel) v).text());
        return n.toString();
    }

    private boolean onScreen(String text) { return shows(activity.getWindow().getDecorView(), text); }

    private void openTimes(int fakeNowMin) {
        launch(fakeNowMin < 0 ? new Intent() : new Intent().putExtra("fakeNowMin", fakeNowMin));
        tapExact("זמני היום");
        idle();
    }

    @Test public void theBadgeShowsTheDaysNumberOnlyDuringTheCountAndTheCardKeepsItsHeight() {
        today("2026-12-21T09:00:00Z");
        launch();
        HomeScreen h = home();
        int plain = h.getHeight();
        assertFalse("no badge on a plain day", badgeShown(h));
        h.goTo(LocalDate.of(2027, 6, 5)); // day 44
        idle();
        assertEquals("the number, in digits", "44", badgeNumber(h));
        assertEquals("the card is as tall as on a plain day", plain, h.getHeight());
        h.goTo(LocalDate.of(2027, 4, 22)); // 15 Nisan: nothing counted yet
        idle();
        assertFalse(badgeShown(h));
        h.goTo(LocalDate.of(2027, 4, 23)); // day 1: one digit, out again
        idle();
        assertTrue(badgeShown(h));
        assertEquals("1", badgeNumber(h));
        h.goTo(LocalDate.of(2027, 5, 2)); // day 10
        idle();
        assertEquals("10", badgeNumber(h));
        h.goTo(LocalDate.of(2027, 6, 11)); // Shavuot: counting is over
        idle();
        assertFalse(badgeShown(h));
    }

    @Test public void theBadgeSlidesAwayAndComesBackWithMotionOn() throws Exception {
        today("2027-06-05T09:00:00Z"); // day 44
        launch();
        HomeScreen h = home();
        android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f);
        h.goTo(LocalDate.of(2027, 6, 11)); // Shavuot
        assertTrue("still there while it slides away", badgeShown(h));
        advance(1000);
        assertFalse(badgeShown(h));
        h.goTo(LocalDate.of(2027, 6, 5));
        advance(1000);
        assertTrue(badgeShown(h));
        h.goTo(LocalDate.of(2027, 6, 11));
        advance(50);
        h.goTo(LocalDate.of(2027, 6, 4)); // turned back half way: the cancelled leaving must not hide it
        advance(1000);
        assertTrue(badgeShown(h));
        assertEquals("43", badgeNumber(h));
        List<View> all = new ArrayList<>();
        walk(h, all);
        for (View v : all) {
            if (!(v instanceof OmerBadge)) continue;
            View inner = ((OmerBadge) v).getChildAt(0);
            assertEquals("fully out again", 0f, inner.getTranslationY(), 0f);
            assertEquals(1f, inner.getAlpha(), 0f);
        }
        h.goTo(LocalDate.of(2027, 5, 1)); // day 9
        advance(1000);
        all.clear();
        walk(h, all);
        SlideLabel tens = null;
        for (View v : all) if (tens == null && v instanceof SlideLabel && v.getParent().getParent().getParent() instanceof OmerBadge) tens = (SlideLabel) v;
        h.goTo(LocalDate.of(2027, 5, 2)); // day 10
        assertTrue("the empty tens place glides open instead of jumping", tens.getLayoutParams().width != android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        advance(1000);
        assertEquals("10", badgeNumber(h));
    }

    @Test public void theBadgeIsAButtonThatSaysWhatItOpens() {
        today("2027-06-05T09:00:00Z");
        launch();
        HomeScreen h = home();
        List<View> all = new ArrayList<>();
        walk(h, all);
        for (View v : all) {
            if (!(v instanceof OmerBadge)) continue;
            AccessibilityNodeInfo info = v.createAccessibilityNodeInfo();
            assertEquals("android.widget.Button", info.getClassName().toString());
            boolean labelled = false;
            for (AccessibilityNodeInfo.AccessibilityAction a : info.getActionList()) labelled |= a.getId() == AccessibilityNodeInfo.ACTION_CLICK && "פתיחת ספירת העומר".contentEquals(a.getLabel());
            assertTrue("the click says what it does", labelled);
            android.graphics.Rect trim = new android.graphics.Rect();
            v.getBackground().getPadding(trim);
            assertTrue("the press highlight is trimmed clear of the \"+\"", trim.top > 0 && trim.top == trim.bottom);
            assertEquals("without moving anything", 0, v.getPaddingTop() + v.getPaddingBottom());
            assertEquals(((android.view.ViewGroup) v.getParent()).getChildAt(0).getBottom(), v.getTop());
            return;
        }
        throw new AssertionError("no badge");
    }

    @Test public void theCardTitleIsInWordsAndFallsBackToThisDaysDigitsWhenThereIsNoRoom() {
        today("2027-05-30T09:00:00Z"); // day 38: the longest words, "שמונה ושלושים"
        openTimes(-1);
        assertTrue("the words", onScreen("שמונה ושלושים יום לעומר"));
        List<View> all = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), all); // the title is hidden from TalkBack (the row speaks), so screen() skips it
        for (View v : all) {
            if (!(v instanceof FitTitle)) continue;
            v.measure(View.MeasureSpec.makeMeasureSpec(1, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); // no room at all (the JVM has no real font widths)
            assertEquals("the digits of the same day", "38 יום לעומר", ((FitTitle) v).getText().toString());
            return;
        }
        throw new AssertionError("no title");
    }

    private Sheet sheet() {
        List<View> all = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), all);
        for (View v : all) if (v instanceof Sheet && ((Sheet) v).isShowing()) return (Sheet) v;
        throw new AssertionError("no sheet");
    }

    private void tapBadge() {
        List<View> all = new ArrayList<>();
        walk(home(), all);
        for (View v : all) if (v instanceof OmerBadge) v.performClick();
        idle();
    }

    private static ZmanReminder saved(long id) { return new ZmanReminderStore(RuntimeEnvironment.getApplication()).get(id); }

    @Test public void theTimesRowOpensTheOmerCardInPlaceAndBackReturnsToWhereTheListWas() {
        today("2027-06-05T09:00:00Z"); // day 44
        openTimes(1200); // late in the day: the list opens scrolled down to "now"
        String row = "ספירת העומר, ארבעה וארבעים יום לעומר";
        assertTrue("the small label", onScreen("ספירת העומר"));
        assertTrue("the count in words", onScreen("ארבעה וארבעים יום לעומר"));
        assertFalse("the weeks are on the Omer card only", onScreen("שהם שישה שבועות ושני ימים"));
        sheet().scrollBodyTo(30);
        tap(row);
        idle();
        assertTrue("the card\n" + dump(), onScreen("שהם שישה שבועות ושני ימים"));
        assertTrue("TalkBack hears the state too", hasExact("תזכורת בערב, בזמן צאת הכוכבים, כבויה"));
        assertFalse("instead of the times, not over them", hasExact("זמני היום") && onScreen("חישוב לפי שיטת אור החיים"));
        tapExact("חזרה לזמני היום");
        idle();
        assertTrue("the times again", onScreen("חישוב לפי שיטת אור החיים"));
        assertFalse("and nothing of the card left above them\n" + dump(), onScreen("שהם שישה שבועות ושני ימים") || onScreen("תזכורת בערב"));
        assertEquals("where the list was", 30, sheet().scrollY());
        tap(row);
        idle();
        activity.onBackPressed(); // the back key: one step, not out
        idle();
        assertTrue(onScreen("חישוב לפי שיטת אור החיים"));
        activity.onBackPressed();
        idle();
        assertFalse(onScreen("חישוב לפי שיטת אור החיים"));
    }

    @Test public void theBadgeOpensTheOmerCardOnItsOwn() {
        today("2027-06-05T09:00:00Z"); // day 44
        launch();
        tapBadge();
        assertTrue("opened\n" + dump(), onScreen("שהם שישה שבועות ושני ימים"));
        assertTrue(onScreen("ארבעה וארבעים יום לעומר"));
        assertFalse("nothing to go back to", hasExact("חזרה לזמני היום"));
        assertFalse(onScreen("חישוב לפי שיטת אור החיים"));
        activity.onBackPressed();
        idle();
        assertFalse("back closes it", onScreen("שהם שישה שבועות ושני ימים"));
    }

    @Test public void aTapOnTheReminderOpensTheAppOnTheOmerCard() {
        today("2027-06-05T09:00:00Z");
        launch(new Intent().setAction(MainActivity.ACTION_OMER));
        assertTrue("on the card\n" + dump(), onScreen("שהם שישה שבועות ושני ימים"));
    }

    @Test public void theOldTapReplayedFromRecentsDoesNotReopenTheCard() {
        today("2027-06-05T09:00:00Z");
        launch(new Intent().setAction(MainActivity.ACTION_OMER).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY));
        assertFalse(onScreen("שהם שישה שבועות ושני ימים"));
    }

    @Test public void theCardsSwitchTurnsAReminderOnAndShowsWhenItRingsNext() {
        today("2027-06-05T09:00:00Z"); // a Saturday: the evening one rings when Shabbat ends
        launch();
        tapBadge();
        assertNull("nothing is saved until touched", saved(ZmanReminder.OMER_EVENING));
        tapExact("הפעלה: תזכורת בערב");
        assertTrue(saved(ZmanReminder.OMER_EVENING).on);
        assertNull("the other one is left alone", saved(ZmanReminder.OMER_MORNING));
        assertTrue("the card says when\n" + dump(), onScreen("שהם שישה שבועות ושני ימים") && shows(activity.getWindow().getDecorView(), "כבויה"));
        tapExact("כיבוי: תזכורת בערב");
        assertFalse(saved(ZmanReminder.OMER_EVENING).on);
    }

    @Test public void theCardFollowsAlreadyCountedPressedInTheShade() {
        today("2027-05-30T09:00:00Z");
        launch();
        tapBadge();
        tapExact("הפעלה: השלמה ביום");
        assertTrue(dump(), has("31 במאי"));
        new com.galaxyjewishcalendar.revived.events.ReminderReceiver().onReceive(activity, new Intent("com.galaxyjewishcalendar.revived.OMER_COUNTED").putExtra("day", LocalDate.of(2027, 5, 31).toEpochDay()));
        activity.onWindowFocusChanged(true); // the shade closes
        idle();
        assertTrue("the next one\n" + dump(), has("1 ביוני") && !has("31 במאי"));
    }

    @Test public void theCardFollowsAlreadyCountedPressedOnAPopUp() {
        today("2027-05-30T18:00:00Z");
        launch();
        tapBadge();
        tapExact("הפעלה: השלמה ביום");
        pressCounted(); // a pop-up notification takes no focus
        idle();
        assertTrue(dump(), goldFrame().lit());
    }

    @Test public void comingBackFromTheShadeDrawsTheCardOnce() {
        today("2027-05-30T18:00:00Z");
        launch();
        tapBadge();
        tapExact("הפעלה: השלמה ביום");
        controller.pause();
        pressCounted();
        controller.resume();
        GoldFrame drawn = goldFrame();
        assertTrue(drawn.lit());
        activity.onWindowFocusChanged(true);
        assertSame("a second drawing would cut the glow", drawn, goldFrame());
    }

    private void pressCounted() {
        new com.galaxyjewishcalendar.revived.events.ReminderReceiver().onReceive(activity, new Intent("com.galaxyjewishcalendar.revived.OMER_COUNTED").putExtra("day", LocalDate.of(2027, 5, 31).toEpochDay()));
    }

    @Test public void savingFromTheCardTurnsItOnAndReturnsToTheCard() {
        today("2027-06-05T09:00:00Z");
        launch();
        tapBadge();
        tap("השלמה ביום, ");
        assertTrue(dump(), hasExact("תזכורת לספירת העומר"));
        assertTrue("a set repeat\n" + dump(), has("כל ימי הספירה"));
        assertFalse("never deleted", hasExact("מחק"));
        tapExact("שמירה והפעלה");
        ZmanReminder r = saved(ZmanReminder.OMER_MORNING);
        assertTrue(r.on);
        assertEquals("netz", r.key);
        assertEquals(120, r.minutes);
        assertTrue("still on the card\n" + dump(), onScreen("שהם שישה שבועות ושני ימים"));
        assertFalse("not the list", hasExact("תזכורת חדשה"));
        assertEquals("the offset of new reminders is not touched", 5, new ZmanReminderStore(RuntimeEnvironment.getApplication()).lastOffset().minutes);
    }

    @Test public void theCardCarriesTheWheatUnlessTheFontIsBig() {
        today("2027-06-05T09:00:00Z");
        launch();
        tapBadge();
        assertEquals("on the card", 1, wheatOnCard());
        activity.finish();
        RuntimeEnvironment.setFontScale(2f);
        launch();
        tapBadge();
        assertEquals("left out at a big font", 0, wheatOnCard());
    }

    private int wheatOnCard() {
        List<View> all = new ArrayList<>();
        walk(sheet(), all);
        int n = 0;
        for (View v : all) if (v instanceof android.widget.ImageView
                && shadowOf(((android.widget.ImageView) v).getDrawable()).getCreatedFromResId() == com.galaxyjewishcalendar.revived.R.drawable.ic_wheat) n++;
        return n;
    }

    @Test public void aFixedHourReplacesTheTimeOfDayAndItsOffset() {
        today("2027-06-05T09:00:00Z");
        launch();
        tapBadge();
        tap("תזכורת בערב, ");
        tap("הזמן, ");
        tap("שעה קבועה");
        tapExact("אישור");
        assertTrue(dump(), has("21:30"));
        assertFalse("no before / after for an hour\n" + dump(), hasExact("אחרי"));
        tapExact("שמירה והפעלה");
        assertEquals(ZmanReminder.clockKey(21 * 60 + 30), saved(ZmanReminder.OMER_EVENING).key);
        assertTrue("the card says the hour\n" + dump(), has("בשעה 21:30"));
    }

    private List<View> everything() {
        List<View> all = new java.util.ArrayList<>();
        walk(activity.findViewById(android.R.id.content), all);
        return all;
    }

    @Test public void theClockDoesNotGoBeforeTheStars() {
        today("2027-06-05T09:00:00Z");
        launch();
        tapBadge();
        tap("תזכורת בערב, ");
        tap("הזמן, ");
        tap("שעה קבועה");
        assertTrue(dump(), has("אפשר לבחור החל מ־20:"));
        for (View v : everything()) if (v instanceof android.widget.EditText && "שעה".contentEquals(String.valueOf(v.getContentDescription()))) ((android.widget.EditText) v).setText("12");
        for (View v : everything()) if (String.valueOf(v.getContentDescription()).startsWith("שעות")) v.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, null);
        tapExact("אישור");
        tapExact("שמירה והפעלה");
        int minute = ZmanReminder.clock(saved(ZmanReminder.OMER_EVENING).key);
        assertTrue("snapped to the first allowed minute " + minute, minute >= 20 * 60 && minute < 20 * 60 + 30);
    }

    @Test public void anHourBeforeTheStarsIsRefused() {
        today("2027-06-05T09:00:00Z");
        ZmanReminder r = ZmanReminder.omerDefault(ZmanReminder.OMER_EVENING);
        new ZmanReminderStore(RuntimeEnvironment.getApplication()).save(r.with(ZmanReminder.clockKey(18 * 60), true, 0, r.days, false, false, 0));
        launch();
        tapBadge();
        tap("תזכורת בערב, ");
        assertTrue(dump(), has("אפשר לבחור החל מ־20:"));
    }

    @Test public void theMorningMinutesStopWhereDaylightDoesAndSayWhy() {
        today("2027-06-05T09:00:00Z");
        launch();
        tapBadge();
        tap("השלמה ביום, ");
        assertFalse("nothing before sunrise is daylight\n" + dump(), hasExact("לפני"));
        assertFalse("three hours after sunrise needs no limit\n" + dump(), has("השלמה עד השקיעה"));
        tap("הזמן, ");
        tap("פלג המנחה");
        assertTrue("says the most and why\n" + dump(), has("אחרי (השלמה עד השקיעה)") && has("בחרו פחות דקות"));
        tapExact("שמירה והפעלה");
        assertNull("not saved", saved(ZmanReminder.OMER_MORNING));
        tap("30 דקות");
        assertFalse(dump(), has("בחרו פחות דקות"));
        for (int i = 0; i < 100; i++) tap("הוספת דקה");
        tapExact("שמירה והפעלה");
        int most = saved(ZmanReminder.OMER_MORNING).minutes;
        assertTrue("+ stopped before sunset " + most, most > 30 && most < 100);
    }

    @Test public void aTypedHourThatIsMovedIsShownBeforeItIsTaken() {
        today("2027-06-05T09:00:00Z");
        launch();
        tapBadge();
        tap("תזכורת בערב, ");
        tap("הזמן, ");
        tap("שעה קבועה");
        for (View v : everything()) if (v instanceof android.widget.EditText && "שעה".contentEquals(String.valueOf(v.getContentDescription()))) ((android.widget.EditText) v).setText("1"); // could still become 10-19, so it waits for "אישור"
        tapExact("אישור");
        assertTrue("stays open\n" + dump(), has("אפשר לבחור החל מ־20:"));
        tapExact("אישור");
        assertFalse(dump(), has("אפשר לבחור"));
    }

    @Test public void theEveningOneCannotBeSetBeforeTheStarsAndOffersOnlyNightfall() {
        today("2027-06-05T09:00:00Z");
        launch();
        tapBadge();
        tap("תזכורת בערב, ");
        assertFalse("there is no before\n" + dump(), hasExact("לפני"));
        assertTrue(hasExact("בזמן") && hasExact("אחרי"));
        tap("הזמן, ");
        assertTrue(dump(), has("רבינו תם"));
        assertFalse("no daytime choice", has("הנץ החמה"));
    }

    @Test public void theListKeepsThePairOnTopOffAndUndeletable() {
        today("2027-06-05T09:00:00Z");
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        tap("תזכורות לזמני היום");
        String seen = dump();
        int own = seen.indexOf("התזכורות שלי"), none = seen.indexOf("עדיין אין תזכורות משלכם"), omer = seen.indexOf("'ספירת העומר'"), evening = seen.indexOf("'תזכורת בערב'"), day = seen.indexOf("'השלמה ביום'");
        assertTrue("the user's own group first, then the pair under its heading\n" + seen, own >= 0 && none > own && omer > none && evening > omer && day > evening);
        tapExact("תזכורת בערב");
        assertTrue(dump(), hasExact("תזכורת לספירת העומר"));
        assertFalse(hasExact("מחק"));
    }

    @Test public void theTimesSlideDownBeforeTheOmerSlidesUp() throws Exception {
        today("2027-06-05T09:00:00Z");
        openTimes(-1);
        android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f);
        findAll("ספירת העומר, ", false).get(0).performClick(); // no idle(): it would run the slide to its end
        assertFalse("the times are still on the way down", hasExact("חזרה לזמני היום"));
        advance(1000);
        assertTrue(dump(), hasExact("חזרה לזמני היום"));
        findAll("חזרה לזמני היום", true).get(0).performClick();
        assertTrue("and the card on its way down", hasExact("חזרה לזמני היום"));
        advance(1000);
        assertTrue(onScreen("חישוב לפי שיטת אור החיים"));
        assertFalse(hasExact("חזרה לזמני היום"));
    }

    @Test public void theCardSilencesTheMorningReminderForTonightsCount() {
        today("2027-05-30T18:00:00Z"); // 21:00 on Sunday: tonight's count is Monday's
        launch();
        tapBadge();
        tapExact("הפעלה: השלמה ביום");
        tapExact("כבר ספרתי");
        assertEquals(LocalDate.of(2027, 5, 31).toEpochDay(), saved(ZmanReminder.OMER_MORNING).date);
        assertTrue("says so, and the next one is a day later\n" + dump(), hasExact("הספירה סומנה") && has("לא תצלצל בפעם הקרובה") && has("1 ביוני") && !has("31 במאי"));
        assertTrue("the wheat is framed", goldFrame().lit());
        tapExact("בעצם לא");
        assertEquals(0, saved(ZmanReminder.OMER_MORNING).date);
        assertTrue("back as it was\n" + dump(), hasExact("כבר ספרתי") && has("31 במאי"));
        assertFalse("and the frame is gone", goldFrame().lit());
    }

    @Test public void theFramedWheatPopsWhenMarkedOnScreen() throws Exception {
        today("2027-05-30T18:00:00Z");
        launch();
        tapBadge();
        tapExact("הפעלה: השלמה ביום");
        android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f);
        ((View) findAll("כבר ספרתי", true).get(0).getParent()).performClick(); // no idle(): it would run the pop to its end
        View box = (View) wheatOnSheet().getParent();
        assertTrue("starts small", box.getScaleX() < 1);
        advance(1000);
        assertEquals(1f, box.getScaleX(), 0.01f);
    }

    @Test public void theWheatLightsUpWithStarsAndGoesDarkAgain() throws Exception {
        today("2027-05-30T18:00:00Z");
        launch();
        tapBadge();
        tapExact("הפעלה: השלמה ביום");
        assertFalse(goldFrame().lit());
        android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f);
        ((View) findAll("כבר ספרתי", true).get(0).getParent()).performClick(); // no idle(): it would run the burst to its end
        assertTrue("stars fly", goldFrame().sparkling());
        advance(2000);
        assertTrue("then it holds still, lit", goldFrame().lit() && !goldFrame().sparkling());
        ((View) findAll("בעצם לא", true).get(0).getParent()).performClick();
        advance(1000);
        assertFalse("dark again", goldFrame().lit());
    }

    @Test public void thePillDrawsBackIntoTheUndoButtonAndOut() throws Exception {
        today("2027-05-30T18:00:00Z");
        launch();
        tapBadge();
        tapExact("הפעלה: השלמה ביום");
        View full = (View) findAll("כבר ספרתי", true).get(0).getParent();
        int wide = full.getWidth(), row = ((View) full.getParent()).getWidth();
        assertTrue("short " + wide + " of " + row, wide > 0 && wide < row * 2 / 3);
        assertEquals("in the middle", row / 2f, full.getLeft() + wide / 2f, 1f);
        android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f);
        full.performClick(); // no idle(): it would run the change to its end
        android.view.ViewGroup pill = (android.view.ViewGroup) findAll("בעצם לא", true).get(0).getParent();
        assertEquals("both labels roll", 2, pill.getChildCount());
        assertEquals("from where it was", wide, pill.getLayoutParams().width);
        advance(600);
        assertEquals(1, pill.getChildCount());
        assertTrue("smaller now " + pill.getWidth(), pill.getWidth() < wide && pill.getWidth() > wide / 2);
        pill.performClick();
        advance(600);
        assertEquals(wide, ((View) findAll("כבר ספרתי", true).get(0).getParent()).getWidth());
        assertFalse(has("בעצם לא"));
    }

    private GoldFrame goldFrame() {
        List<View> all = new ArrayList<>();
        walk(sheet(), all);
        for (View v : all) if (v instanceof GoldFrame) return (GoldFrame) v;
        throw new AssertionError("no frame\n" + dump());
    }

    private View wheatOnSheet() {
        List<View> all = new ArrayList<>();
        walk(sheet(), all);
        for (View v : all) if (v instanceof android.widget.ImageView
                && shadowOf(((android.widget.ImageView) v).getDrawable()).getCreatedFromResId() == com.galaxyjewishcalendar.revived.R.drawable.ic_wheat) return v;
        throw new AssertionError("no wheat\n" + dump());
    }

    @Test public void theMarkDoesNotNeedTheMorningReminder() {
        today("2027-05-30T18:00:00Z");
        launch();
        tapBadge();
        tapExact("כבר ספרתי"); // the morning reminder was never switched on
        assertTrue(dump(), hasExact("הספירה סומנה") && goldFrame().lit() && !has("לא תצלצל בפעם הקרובה"));
        assertFalse("and it stays off", saved(ZmanReminder.OMER_MORNING).on);
        tapExact("הפעלה: השלמה ביום");
        assertTrue("switching it on keeps the mark\n" + dump(), hasExact("בעצם לא") && has("לא תצלצל בפעם הקרובה"));
        tapExact("כיבוי: השלמה ביום");
        assertTrue(dump(), hasExact("בעצם לא") && goldFrame().lit());
    }

    @Test public void onceTheMorningHasPassedThereIsNothingToSilence() {
        today("2027-05-30T09:00:00Z"); // noon: the morning reminder of this day has rung
        launch();
        tapBadge();
        tapExact("הפעלה: השלמה ביום");
        tapExact("כבר ספרתי");
        assertTrue("marked, with nothing to silence\n" + dump(), hasExact("הספירה סומנה") && !has("לא תצלצל בפעם הקרובה"));
    }

    @Test public void theStateLineSlidesWhenTheSwitchTurns() throws Exception {
        today("2027-06-05T09:00:00Z");
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        tap("תזכורות לזמני היום");
        android.animation.ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f);
        findAll("הפעלה: תזכורת בערב", true).get(0).performClick(); // no idle(): it would run the slide to its end
        assertTrue("the old line is still on its way out\n" + dump(), count("כבויה") == 2);
        advance(1000);
        assertEquals("gone, the other reminder's stays", 1, count("כבויה"));
    }

    private int count(String exact) {
        int n = 0;
        List<View> all = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), all); // the leaving line is hidden from TalkBack, so screen() does not list it
        for (View v : all) if (v instanceof TextView && v.isShown() && text(v).equals(exact)) n++;
        return n;
    }

    @Test public void todayIsSaidOnlyOverTodaysCount() {
        today("2027-06-05T09:00:00Z"); // day 44
        launch();
        tapBadge();
        assertTrue(dump(), hasExact("היום"));
        sheet().dismiss();
        home().goTo(LocalDate.of(2027, 5, 2)); // another day of the count
        idle();
        tapBadge();
        assertFalse(dump(), hasExact("היום"));
    }

    @Test public void noCardOnAPlainDay() {
        today("2026-12-21T09:00:00Z");
        openTimes(-1);
        assertFalse(onScreen("לעומר"));
        assertFalse(has("ספירת העומר, ארבעה"));
    }

    @Test public void onShabbatTheTimesCardNamesTheWeeksPortionOnItsOwnLine() {
        today("2027-06-12T09:00:00Z"); // Saturday
        openTimes(-1);
        assertTrue(onScreen("פרשת נשא"));
    }

    @Test public void thePortionLineIsOnlyOnShabbatAndNotOnAFestivalShabbat() {
        today("2027-06-11T09:00:00Z"); // Friday
        openTimes(-1);
        assertFalse(onScreen("פרשת נשא"));
        activity.finish();
        today("2027-04-24T09:00:00Z"); // Shabbat of Pesach: the festival has its own reading
        openTimes(-1);
        for (View v : screen()) if (v instanceof TextView) assertFalse(text(v), text(v).startsWith("פרשת "));
    }
}
