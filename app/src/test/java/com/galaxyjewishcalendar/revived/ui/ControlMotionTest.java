package com.galaxyjewishcalendar.revived.ui;

import com.galaxyjewishcalendar.revived.Today;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/**
 * Switches, option marks, the picker's sliders and the day change ease instead of jumping. As in AnimationTest the middle of a motion
 * cannot be sampled (idling runs it to the end), so each test checks the start (before idling), not instant, and the end.
 */
@RunWith(RobolectricTestRunner.class)
public class ControlMotionTest extends AppDriver {
    private float density() { return activity.getResources().getDisplayMetrics().density; }

    private void motionOn() throws Exception { ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f); }

    private <T extends View> List<T> all(Class<T> type) {
        List<View> out = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), out);
        List<T> r = new ArrayList<>();
        for (View v : out) if (type.isInstance(v) && v.isShown()) r.add(type.cast(v));
        return r;
    }

    private List<Float> amts(Class<? extends AmtView> type) {
        List<Float> r = new ArrayList<>();
        for (AmtView v : all(type)) r.add(v.amt);
        return r;
    }

    private void settings() { tapExact("עוד"); tapExact("הגדרות"); }

    /** The display screen of Settings (the preview, the switches and the holiday names). */
    private void display() { settings(); tapExact("תצוגה"); }

    private void picker() { tapExact("עוד"); tap("מעבר לתאריך"); }

    @Test public void settingsSwitchEasesToItsNewState() throws Exception {
        launch();
        display();
        motionOn();
        List<Float> before = amts(SwitchView.class); // the first is this one, the second the contrast switch (the look card is below the calendar card)
        assertTrue(before.size() > 1);
        need("הצג גם את התאריך הלועזי", false, 0).performClick(); // no idle: the motion has only just started
        assertEquals("starts where it was", before, amts(SwitchView.class));
        advance(500);
        List<Float> after = amts(SwitchView.class);
        assertEquals(1f - before.get(0), after.get(0), 0.001f);
        assertEquals("the contrast switch stays as it was", before.get(1), after.get(1), 0.001f);
    }

    /** The count on a group of the cycles page pops in at 1 and out at 0, and its number rolls in place (no jump) in between. */
    @Test public void theCycleCountBadgePopsInAndOutAndItsNumberRolls() throws Exception {
        allCyclesOn();
        launch();
        settings();
        tap("מסלולי לימוד");
        tap("מוסר וחסידות, ");
        motionOn();
        SlideLabel badge = null; // hidden from TalkBack, so it is found by walking the views; "3" is the only group with three on
        for (SlideLabel t : all(SlideLabel.class)) if (t.text().equals("3")) badge = t;
        assertNotNull(badge);
        need("חפץ חיים", true, 0).performClick();
        assertEquals("2", badge.text());
        assertEquals("the old number is still there while the new one rolls in", 2, badge.getChildCount());
        View entering = badge.getChildAt(1);
        assertTrue("the number going down comes in from above", entering.getTranslationY() < 0);
        assertEquals("the badge itself does not jump", 1f, badge.getScaleX(), 0.001f);
        advance(500);
        assertEquals(1, badge.getChildCount());
        need("שמירת הלשון", true, 0).performClick();
        advance(500);
        need("תניא יומי", true, 0).performClick();
        assertEquals("starts where it was", 1f, badge.getAlpha(), 0.001f);
        advance(500);
        assertEquals("gone, but its place stays", View.INVISIBLE, badge.getVisibility());
        need("תניא יומי", true, 0).performClick();
        assertEquals("starts from nothing", 0f, badge.getAlpha(), 0.001f);
        assertEquals(View.VISIBLE, badge.getVisibility());
        advance(500);
        assertEquals(1f, badge.getAlpha(), 0.001f);
        assertEquals(1f, badge.getScaleX(), 0.001f);
        assertEquals("1", badge.text());
    }

    /** A counter that changes width (9 to 10) does not snap: it holds its old width at the start of the change, and follows the text again after. */
    @Test public void aRollingCounterGlidesItsWidth() throws Exception {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        android.widget.FrameLayout host = new android.widget.FrameLayout(c);
        SlideLabel counter = new SlideLabel(c, 14, 0xFFFFFFFF).vertical().wrapping();
        host.addView(counter, new android.widget.FrameLayout.LayoutParams(-2, -2));
        counter.set("9", 0);
        host.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST));
        host.layout(0, 0, 1000, 1000);
        motionOn();
        counter.getLayoutParams().width = -2;
        counter.set("10", 1);
        assertEquals("both numbers are there while it rolls", 2, counter.getChildCount());
        advance(500);
        assertEquals("settled: one number, width follows the text again", 1, counter.getChildCount());
        assertEquals(-2, counter.getLayoutParams().width);
    }

    @Test public void optionMarkFillsAndTheOldOneEmpties() throws Exception {
        launch();
        settings();
        tapExact("שבת וחג");
        motionOn();
        List<Float> before = amts(RadioMark.class);
        need("20 דקות", false, 0).performClick();
        assertEquals("starts where it was", before, amts(RadioMark.class));
        advance(500);
        List<Float> after = amts(RadioMark.class);
        assertNotEquals("ends with another option marked", before, after);
        float sumBefore = 0, sumAfter = 0;
        for (float f : before) sumBefore += f;
        for (float f : after) sumAfter += f;
        assertEquals("still one mark per group", sumBefore, sumAfter, 0.001f);
    }

    /** The picker's calendar switch (the home bar has one too, under the sheet; the sheet's comes last). */
    private Segmented pickerSwitch() { List<Segmented> s = all(Segmented.class); return s.get(s.size() - 1); }

    @Test public void pickerCalendarSwitchSlidesItsThumb() throws Exception {
        launch();
        picker();
        motionOn();
        Segmented seg = pickerSwitch();
        float x0 = seg.thumbShift();
        need("לועזי", false, 0).performClick();
        assertEquals("starts in place", x0, seg.thumbShift(), 0.5f);
        advance(500);
        assertNotEquals("ends under the other label", x0, seg.thumbShift(), 1f);
    }

    /** A second tap while the thumb is still sliding turns it back from where it is (it used to jump to the first target, then slide). */
    @Test public void homeCalendarSwitchReversedMidwayDoesNotSnap() throws Exception {
        launch();
        motionOn();
        Segmented seg = all(Segmented.class).get(0);
        float x0 = seg.thumbShift();
        need("לועזי", true, 0).performClick(); // no idle: the slide has only just started (the middle cannot be sampled, see the class note)
        need("עברי", true, 0).performClick();
        assertEquals("turning back starts where the thumb is", x0, seg.thumbShift(), 0.5f);
        advance(500);
        assertEquals(0, seg.selected());
        assertEquals(x0, seg.thumbShift(), 0.5f);
    }

    @Test public void pickerUnitSlidesSideways() throws Exception {
        launch();
        picker();
        SlideLabel unit = null;
        for (SlideLabel s : all(SlideLabel.class)) if (s.text().equals("יום")) unit = s;
        motionOn();
        need("יחידה הבאה", false, 0).performClick();
        assertEquals("old and new are both there while it slides", 2, unit.getChildCount());
        advance(500);
        assertEquals(1, unit.getChildCount());
        assertEquals("שבוע", unit.text());
    }

    @Test public void pickerTodayPillIsThereOnlyAwayFromTodayAndPicksToday() {
        launch();
        picker();
        View pill = null;
        List<View> every = new ArrayList<>(); // the pill is INVISIBLE on today, which all() leaves out
        walk(activity.getWindow().getDecorView(), every);
        for (View t : every) if ("בחירת התאריך של היום".contentEquals(String.valueOf(t.getContentDescription()))) pill = t;
        assertNotNull(pill);
        assertEquals("on today there is nothing to pick", View.INVISIBLE, pill.getVisibility());
        need("יחידה הבאה", false, 0).performClick();
        need("קדימה", false, 0).performClick(); // a week on
        assertEquals(View.VISIBLE, pill.getVisibility());
        pill.performClick();
        assertEquals(View.INVISIBLE, pill.getVisibility());
    }

    @Test public void monthAndYearTitlesChangeWithTheGridWhenTheCalendarSwitches() throws Exception {
        launch();
        motionOn();
        com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode g = com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode.GREGORIAN;
        LocalDate today = Today.date();
        com.galaxyjewishcalendar.revived.calendar.MonthModel gm = com.galaxyjewishcalendar.revived.calendar.MonthModel.build(g, com.galaxyjewishcalendar.revived.calendar.MonthModel.monthStart(g, today), today, today);
        need("לועזי", true, 0).performClick();
        assertFalse("the old title stays until the fade has taken it away, no jump", hasExact(gm.monthTitle));
        advance(800);
        assertEquals(1f, need(gm.monthTitle, true, 0).getAlpha(), 0.001f);
    }

    @Test public void twoDaysWithoutEventsKeepTheSamePictureInPlace() throws Exception {
        launch();
        tapExact("אירועי היום");
        motionOn();
        View picture = textView("אין אירועים ביום זה");
        need("היום הבא", false, 0).performClick();
        org.junit.Assert.assertSame("the same picture is not redrawn or slid", picture, textView("אין אירועים ביום זה"));
        assertEquals(0f, picture.getTranslationX(), 0.001f);
        assertEquals(1f, picture.getAlpha(), 0.001f);
    }

    /** The weekday and the other calendar's date have a fixed slot each; moving the day wheel rolls the weekday and the day, not the month or the year. */
    @Test public void pickerDateSlotsRollOnlyWhatChanged() throws Exception {
        launch();
        picker();
        motionOn();
        SlideLabel weekday = null, month = null;
        for (SlideLabel s : all(SlideLabel.class)) {
            if (java.util.Arrays.asList("ראשון", "שני", "שלישי", "רביעי", "חמישי", "שישי", "שבת").contains(s.text())) weekday = s;
            if (s.text().startsWith("ב") && s.getWidth() > 0 && s.getHeight() > 0 && s.getChildCount() == 1 && s.getAccessibilityLiveRegion() == View.ACCESSIBILITY_LIVE_REGION_NONE) month = s;
        }
        assertNotNull(weekday);
        assertNotNull(month);
        String m = month.text();
        int slot = weekday.getWidth();
        all(Wheel.class).get(0).performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null);
        assertEquals("the weekday rolls: old and new are both there", 2, weekday.getChildCount());
        assertEquals("the month did not change, so it does not move", m, month.text());
        assertEquals("the slot keeps its width", slot, weekday.getWidth());
        advance(500);
        assertEquals(1, weekday.getChildCount());
    }

    /** What the open time sheet's title says: the title and the chosen time. */
    private String spokenTime() {
        for (TextView v : all(TextView.class)) if (desc(v).startsWith("שעת התחלה ")) return desc(v);
        throw new AssertionError("no title that speaks the time");
    }

    @Test public void timeSheetAnnouncesTheTimeAndTheFormTimeRollsOnlyItsChangedDigits() throws Exception {
        launch();
        tap("אירוע חדש");
        tap("שעת התחלה");
        motionOn();
        String before = spokenTime(); // the title speaks the chosen time
        need("+שעה", false, 0).performClick();
        assertNotEquals("the sheet announces the new time", before, spokenTime());
        need("אישור", true, 0).performClick();
        View box = null;
        List<View> every = new ArrayList<>(); // the form sits under the closing sheet, so all() would leave it out
        walk(activity.getWindow().getDecorView(), every);
        for (View v : every) if (String.valueOf(v.getContentDescription()).startsWith("שעת התחלה,")) box = v;
        assertNotNull(box);
        List<View> parts = new ArrayList<>();
        walk(box, parts);
        List<SlideLabel> formDigits = new ArrayList<>();
        for (View v : parts) if (v instanceof SlideLabel) formDigits.add((SlideLabel) v);
        assertEquals("the hour digit in the form rolls, it does not jump", 2, formDigits.get(1).getChildCount());
        assertEquals("the minute did not change", 1, formDigits.get(3).getChildCount());
        advance(500);
        assertEquals(1, formDigits.get(1).getChildCount());
    }

    @Test public void learningRoutesCaptionAndClearButtonEaseWhenNothingIsChosen() throws Exception {
        allCyclesOn();
        launch();
        settings();
        tap("מסלולי לימוד");
        motionOn();
        TextView clear = (TextView) need("ניקוי כל המסלולים", true, 0);
        int on = clear.getCurrentTextColor();
        clear.performClick();
        assertEquals("the colour has not jumped yet", on, clear.getCurrentTextColor());
        advance(500);
        assertNotEquals("and has arrived", on, clear.getCurrentTextColor());
        assertTrue(has("לא נבחר אף מסלול"));
    }

    @Test public void pickerWheelGlidesOneRow() throws Exception {
        launch();
        picker();
        motionOn();
        View wheel = all(Wheel.class).get(0); // the day wheel is the first of three
        wheel.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null);
        float y = ((ViewGroup) wheel).getChildAt(2).getTranslationY();
        assertTrue("rows start one step below and glide up", y > 0);
        advance(500);
        assertEquals(0f, ((ViewGroup) wheel).getChildAt(2).getTranslationY(), 0.001f);
    }

    @Test public void typedDayLargerThanTheMonthIsRefused() {
        launch();
        picker();
        type("יום", "32");
        assertEquals("the second digit made 32: refused", "3", ((EditText) byDesc("יום")).getText().toString());
    }

    @Test public void dayChangeSlidesTheOldTextAwayTheWayTheDateMoved() throws Exception {
        launch();
        motionOn();
        LocalDate later = Today.date().getDayOfMonth() < 28 ? Today.date().plusDays(1) : Today.date().minusDays(1);
        float shift = Motion.CARD_SHIFT_DP * density();
        need(AppFlowTest.cellLabel(later), false, 0).performClick();
        View heb = textView(com.galaxyjewishcalendar.revived.calendar.MonthModel.hebrewFull(later));
        float dir = later.isAfter(Today.date()) ? 1f : -1f;
        assertEquals("the new text starts on the side of the other day", -dir * shift, heb.getTranslationX(), 0.5f);
        assertEquals("and clear", 0f, heb.getAlpha(), 0.001f);
        advance(500);
        assertEquals(0f, heb.getTranslationX(), 0.001f);
        assertEquals(1f, heb.getAlpha(), 0.001f);
        need(AppFlowTest.cellLabel(Today.date()), false, 0).performClick(); // back: the other way
        View back = textView(com.galaxyjewishcalendar.revived.calendar.MonthModel.hebrewFull(Today.date()));
        assertEquals("going back slides from the opposite side", dir * shift, back.getTranslationX(), 0.5f);
        advance(500);
    }

    private View textView(String text) {
        for (View v : screen()) if (v instanceof android.widget.TextView && ((android.widget.TextView) v).getText().toString().equals(text)) return v;
        throw new AssertionError("no text " + text + "\n" + dump());
    }

    private int addButtonTop() { return textView("אירוע חדש").getTop(); } // inside the sheet body: the same value means the same height above it

    @Test public void aDayWithOneEventIsAsTallAsADayWithNone() {
        launch();
        tapExact("אירועי היום");
        int empty = addButtonTop();
        back();
        tap("אירוע חדש");
        type("כותרת", "E2Eone");
        tapExact("שמירה");
        tapExact("אירועי היום");
        assertEquals("one event takes the same height as none", empty, addButtonTop());
    }

    @Test public void sheetSlidesToItsNewHeightWhenTheDayChanges() throws Exception {
        LocalDate d = Today.date();
        com.galaxyjewishcalendar.revived.events.EventStore st = new com.galaxyjewishcalendar.revived.events.EventStore(org.robolectric.RuntimeEnvironment.getApplication());
        for (int i = 0; i < 3; i++) st.insert(new com.galaxyjewishcalendar.revived.events.Event(0, "E2Ex" + i, d, 600 + 100 * i, d, 660 + 100 * i, com.galaxyjewishcalendar.revived.events.Event.Repeat.ONCE, 0));
        launch();
        tapExact("אירועי היום");
        motionOn();
        ViewGroup list = (ViewGroup) textView("3 אירועים").getParent();
        int old = list.getHeight();
        need("היום הבא", false, 0).performClick(); // an empty day: much shorter
        assertEquals("the list starts from the height it had", old, list.getLayoutParams().height);
        advance(500);
        assertEquals("and ends as plain wrap", ViewGroup.LayoutParams.WRAP_CONTENT, list.getLayoutParams().height);
        assertTrue("with the empty picture in it", has("אין אירועים ביום זה"));
    }

    @Test public void aDeletedEventOfSeveralFoldsAwayWhileTheOthersStayWhereTheyAre() throws Exception {
        LocalDate d = Today.date();
        com.galaxyjewishcalendar.revived.events.EventStore st = new com.galaxyjewishcalendar.revived.events.EventStore(org.robolectric.RuntimeEnvironment.getApplication());
        for (int i = 0; i < 3; i++) st.insert(new com.galaxyjewishcalendar.revived.events.Event(0, "E2Ex" + i, d, 600 + 100 * i, d, 660 + 100 * i, com.galaxyjewishcalendar.revived.events.Event.Repeat.ONCE, 0));
        launch();
        tapExact("אירועי היום");
        motionOn();
        View keptFirst = textView("E2Ex0"), keptLast = textView("E2Ex2"), doomed = textView("E2Ex1");
        need("מחק את E2Ex1", false, 0).performClick();
        assertTrue("it is still there when the motion starts", doomed.isAttachedToWindow() && doomed.isShown());
        advance(500);
        assertFalse("then it is gone", doomed.isShown());
        assertSame("the other rows were not drawn again", keptFirst, textView("E2Ex0"));
        assertSame(keptLast, textView("E2Ex2"));
        assertTrue("the count follows", has("2 אירועים"));
    }

    @Test public void theEventsCardHasTheSamePillAndItReturnsToToday() {
        launch();
        tapExact("אירועי היום");
        assertFalse("on today there is nothing to go back to", has("חזרה להיום"));
        need("היום הבא", false, 0).performClick();
        assertTrue(has("חזרה להיום"));
        tapExact("חזרה להיום");
        assertFalse(has("חזרה להיום"));
        assertTrue("today again", has(com.galaxyjewishcalendar.revived.calendar.MonthModel.hebrewFull(Today.date())));
    }

    @Test public void deleteAllIsThereOnlyOnADayWithSeveralEvents() {
        LocalDate d = Today.date();
        com.galaxyjewishcalendar.revived.events.EventStore st = new com.galaxyjewishcalendar.revived.events.EventStore(org.robolectric.RuntimeEnvironment.getApplication());
        for (int i = 0; i < 2; i++) st.insert(new com.galaxyjewishcalendar.revived.events.Event(0, "E2Ex" + i, d, 600 + 100 * i, d, 660 + 100 * i, com.galaxyjewishcalendar.revived.events.Event.Repeat.ONCE, 0));
        launch();
        tapExact("אירועי היום");
        assertTrue("two events: the button is there when the card opens, without growing in", has("מחק את כל האירועים"));
        need("היום הבא", false, 0).performClick();
        assertTrue("an empty day: gone", !has("מחק את כל האירועים"));
        need("היום הקודם", false, 0).performClick();
        assertTrue("and back", has("מחק את כל האירועים"));
    }

    @Test public void quickJumpGlidesTheWheel() throws Exception {
        launch();
        picker();
        motionOn();
        View wheel = all(Wheel.class).get(0);
        need("יום קדימה", false, 0).performClick();
        assertTrue("rows start one step below and glide up", ((ViewGroup) wheel).getChildAt(2).getTranslationY() > 0);
        advance(500);
        assertEquals(0f, ((ViewGroup) wheel).getChildAt(2).getTranslationY(), 0.001f);
        need("יום אחורה", false, 0).performClick();
        assertTrue("going back glides the other way", ((ViewGroup) wheel).getChildAt(2).getTranslationY() < 0);
        advance(500);
    }

    @Test public void dragTheCalendarSwitchWithAFinger() {
        launch();
        picker();
        Segmented seg = pickerSwitch();
        assertEquals(0, seg.selected());
        float y = seg.getHeight() / 2f, w = seg.getWidth();
        drag(seg, w * 0.75f, y, w * 0.15f, y, 6, 200); // the Hebrew label is on the right: drag the thumb left to the Gregorian one
        assertEquals("the thumb followed the finger to the other label", 1, seg.selected());
        drag(seg, w * 0.25f, y, w * 0.85f, y, 6, 200);
        assertEquals(0, seg.selected());
    }

    @Test public void swipeTheUnitSelector() {
        launch();
        picker();
        SlideLabel unit = null;
        for (SlideLabel s : all(SlideLabel.class)) if (s.text().equals("יום")) unit = s;
        View box = (View) unit.getParent();
        float y = box.getHeight() / 2f, w = box.getWidth();
        drag(box, w * 0.3f, y, w * 0.7f, y, 6, 200);
        assertEquals("a swipe right moves to the next unit, like the arrow", "שבוע", unit.text());
        drag(box, w * 0.7f, y, w * 0.3f, y, 6, 200);
        assertEquals("a swipe left goes back", "יום", unit.text());
    }

    @Test public void hebrewYearAndDayAreLetters() {
        launch();
        picker();
        for (String f : new String[] {"יום", "שנה"}) {
            String t = ((EditText) byDesc(f)).getText().toString();
            assertTrue(f + " should be Hebrew letters, was " + t, t.matches("[א-ת״׳]+"));
        }
    }

    @Test public void dragTheDaySheetDownToClose() {
        launch();
        tapExact("אירועי היום");
        Sheet sheet = all(Sheet.class).get(0);
        float x = sheet.getWidth() / 2f, y = sheet.getHeight() - 260; // above the close button, which now sits at the bottom
        drag(sheet, x, y, x, y + 20, 4, 100);
        assertTrue("a small pull springs back", sheet.isShowing());
        drag(sheet, x, y - 200, x, y + 150, 6, 150); // from the middle of the panel to far below its top
        assertTrue("a long pull closes it", !sheet.isShowing());
    }

    @Test public void swipeTheDaySheetForTheNextDay() {
        launch();
        tapExact("אירועי היום");
        Sheet sheet = all(Sheet.class).get(0);
        LocalDate d = Today.date();
        assertTrue(has(com.galaxyjewishcalendar.revived.calendar.MonthModel.hebrewFull(d)));
        float y = sheet.getHeight() - 150, w = sheet.getWidth();
        drag(sheet, w * 0.2f, y, w * 0.8f, y, 6, 200); // finger right = the next day
        assertTrue("next day", has(com.galaxyjewishcalendar.revived.calendar.MonthModel.hebrewFull(d.plusDays(1))));
        drag(sheet, w * 0.8f, y, w * 0.2f, y, 6, 200);
        assertTrue("and back", has(com.galaxyjewishcalendar.revived.calendar.MonthModel.hebrewFull(d)));
    }

    @Test public void eventRowSlidesBetweenTwoDaysWithEvents() throws Exception {
        LocalDate d = Today.date(), o = d.getDayOfMonth() < 28 ? d.plusDays(1) : d.minusDays(1);
        com.galaxyjewishcalendar.revived.events.EventStore st = new com.galaxyjewishcalendar.revived.events.EventStore(org.robolectric.RuntimeEnvironment.getApplication());
        st.insert(new com.galaxyjewishcalendar.revived.events.Event(0, "E2Eaaa", d, 600, d, 660, com.galaxyjewishcalendar.revived.events.Event.Repeat.ONCE, 0));
        st.insert(new com.galaxyjewishcalendar.revived.events.Event(0, "E2Ebbb", o, 600, o, 660, com.galaxyjewishcalendar.revived.events.Event.Repeat.ONCE, 0));
        launch();
        motionOn();
        need(AppFlowTest.cellLabel(o), false, 0).performClick();
        View title = textView("E2Ebbb");
        float dir = o.isAfter(d) ? 1f : -1f;
        assertEquals("the new event starts on the side of the other day", -dir * Motion.CARD_SHIFT_DP * density(), title.getTranslationX(), 0.5f);
        assertEquals(0f, title.getAlpha(), 0.001f);
        advance(600);
        assertEquals(0f, title.getTranslationX(), 0.001f);
        assertEquals(1f, title.getAlpha(), 0.001f);
    }

    @Test public void settingsTodayButtonSitsBesideTheExplanation() {
        launch();
        display();
        View today = need("הצג את היום הנוכחי בתצוגה המקדימה");
        View cap = textView("כך ייראה השבוע לפי ההגדרות");
        assertEquals("same row", cap.getParent(), today.getParent());
        assertTrue("the button is at the left, the text at the right", today.getLeft() < cap.getLeft());
    }

    @Test public void previewStaysSteadyWhileOnlyWhatChangedFades() throws Exception {
        launch();
        display();
        motionOn();
        need("נקודה", false, 0).performClick();
        java.util.List<CellView> cells = all(CellView.class);
        for (int i = Math.max(0, cells.size() - 7); i < cells.size(); i++)
            assertEquals("the new week is drawn fully from the first frame, so unchanged parts never dip", 1f, cells.get(i).getAlpha(), 0.001f);
        advance(1000);
        assertEquals(1f, cells.get(cells.size() - 1).getAlpha(), 0.001f);
    }

    @Test public void settingsTodayButtonKeepsAMarginFromTheCardEdge() {
        launch();
        display();
        View today = need("הצג את היום הנוכחי בתצוגה המקדימה");
        assertTrue("margin at the left, " + today.getLeft(), today.getLeft() >= 12 * density());
    }
}
