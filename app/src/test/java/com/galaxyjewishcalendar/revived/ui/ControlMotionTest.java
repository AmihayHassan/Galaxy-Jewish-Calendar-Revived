package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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

    private static void walk(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) walk(((ViewGroup) v).getChildAt(i), out);
    }

    private List<Float> amts(Class<? extends AmtView> type) {
        List<Float> r = new ArrayList<>();
        for (AmtView v : all(type)) r.add(v.amt);
        return r;
    }

    private void settings() { tapExact("עוד"); tapExact("הגדרות"); }

    private void picker() { tapExact("עוד"); tap("מעבר לתאריך"); }

    @Test public void settingsSwitchEasesToItsNewState() throws Exception {
        launch();
        settings();
        motionOn();
        List<Float> before = amts(SwitchView.class);
        assertEquals(1, before.size());
        need("הצג גם את התאריך הלועזי", false, 0).performClick(); // no idle: the motion has only just started
        assertEquals("starts where it was", before, amts(SwitchView.class));
        advance(500);
        assertNotEquals("ends in the other state", before, amts(SwitchView.class));
        assertEquals(1f - before.get(0), amts(SwitchView.class).get(0), 0.001f);
    }

    @Test public void optionMarkFillsAndTheOldOneEmpties() throws Exception {
        launch();
        settings();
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

    @Test public void pickerCalendarSwitchSlidesItsThumb() throws Exception {
        launch();
        picker();
        motionOn();
        Segmented seg = all(Segmented.class).get(0);
        float x0 = seg.thumbShift();
        need("לועזי", false, 0).performClick();
        assertEquals("starts in place", x0, seg.thumbShift(), 0.5f);
        advance(500);
        assertNotEquals("ends under the other label", x0, seg.thumbShift(), 1f);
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
        LocalDate later = LocalDate.now().getDayOfMonth() < 28 ? LocalDate.now().plusDays(1) : LocalDate.now().minusDays(1);
        float shift = Motion.CARD_SHIFT_DP * density();
        need(AppFlowTest.cellLabel(later), false, 0).performClick();
        View heb = textView(com.galaxyjewishcalendar.revived.calendar.MonthModel.hebrewFull(later));
        float dir = later.isAfter(LocalDate.now()) ? 1f : -1f;
        assertEquals("the new text starts on the side of the other day", -dir * shift, heb.getTranslationX(), 0.5f);
        assertEquals("and clear", 0f, heb.getAlpha(), 0.001f);
        advance(500);
        assertEquals(0f, heb.getTranslationX(), 0.001f);
        assertEquals(1f, heb.getAlpha(), 0.001f);
        need(AppFlowTest.cellLabel(LocalDate.now()), false, 0).performClick(); // back: the other way
        View back = textView(com.galaxyjewishcalendar.revived.calendar.MonthModel.hebrewFull(LocalDate.now()));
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
        LocalDate d = LocalDate.now();
        com.galaxyjewishcalendar.revived.events.EventStore st = new com.galaxyjewishcalendar.revived.events.EventStore(org.robolectric.RuntimeEnvironment.getApplication());
        for (int i = 0; i < 3; i++) st.insert(new com.galaxyjewishcalendar.revived.events.Event(0, "E2Ex" + i, d, 600 + 100 * i, d, 660 + 100 * i, com.galaxyjewishcalendar.revived.events.Event.Repeat.ONCE, 0));
        launch();
        tapExact("אירועי היום");
        motionOn();
        Sheet sheet = all(Sheet.class).get(0);
        need("היום הבא", false, 0).performClick(); // an empty day: much shorter
        assertTrue("the panel is gliding to its new height", sheet.resizing());
        advance(500);
        assertTrue("and has arrived", !sheet.resizing());
    }
}
