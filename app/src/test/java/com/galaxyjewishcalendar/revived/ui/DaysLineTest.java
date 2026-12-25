package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.os.Looper;
import android.view.View;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import java.time.Duration;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

/** The line of chosen days always ends up as the line drawn at once for the same days, however the user got there: one day is "יום", every day is "כל יום", Sunday to Thursday has its dash. */
@RunWith(RobolectricTestRunner.class)
public class DaysLineTest {
    private static final String TAIL = " בשעה 22:36";
    private Activity a;
    private DaysLine line;

    @Before public void motionOn() throws Exception {
        ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f);
        a = Robolectric.buildActivity(Activity.class).setup().get();
        line = new DaysLine(a, 14, Colors.ON_SURFACE);
        a.setContentView(line);
    }

    private void advance(long ms) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)); }

    private static int width(View v) {
        v.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        return v.getMeasuredWidth();
    }

    /** The line as it is drawn at once for these days. */
    private DaysLine drawn(int days) {
        DaysLine fresh = new DaysLine(a, 14, Colors.ON_SURFACE);
        fresh.set(days, TAIL, false);
        return fresh;
    }

    private void assertSettlesLike(int days) {
        advance(1000);
        DaysLine expected = drawn(days);
        assertEquals(expected.lead(), line.lead());
        assertEquals(width(expected), width(line));
    }

    @Test public void theFirstWordFollowsTheNumberOfDays() {
        line.set(0b0000010, TAIL, true);
        assertEquals("one day", "יום ", line.lead());
        line.set(0b0001010, TAIL, true);
        assertEquals("more days", "ימים ", line.lead());
        line.set(ZmanReminder.EVERY_DAY, TAIL, true);
        assertEquals("every day", "כל יום", line.lead());
        assertSettlesLike(ZmanReminder.EVERY_DAY);
    }

    @Test public void everyDayFoldsTheLettersAwayAndBack() {
        line.set(0x3F, TAIL, false);
        line.set(ZmanReminder.EVERY_DAY, TAIL, true);
        assertSettlesLike(ZmanReminder.EVERY_DAY);
        line.set(0x3F, TAIL, true);
        assertSettlesLike(0x3F);
    }

    @Test public void sundayToThursdayIsOneRangeAndBuildingItInOrderEndsThere() {
        int days = 0;
        for (int i = 0; i < 5; i++) { days |= 1 << i; line.set(days, TAIL, true); advance(150); }
        assertSettlesLike(ZmanReminder.WEEKDAYS);
        line.set(ZmanReminder.WEEKDAYS | 0x20, TAIL, true);
        assertSettlesLike(ZmanReminder.WEEKDAYS | 0x20);
    }

    @Test public void turningRoundInTheMiddleOfAMorphSettlesCleanly() {
        line.set(0x3F, TAIL, false);
        line.set(ZmanReminder.EVERY_DAY, TAIL, true);
        advance(80);
        line.set(0x3F, TAIL, true);
        advance(60);
        line.set(ZmanReminder.EVERY_DAY, TAIL, true);
        advance(40);
        line.set(ZmanReminder.WEEKDAYS, TAIL, true);
        assertSettlesLike(ZmanReminder.WEEKDAYS);
    }

    @Test public void withoutMotionEverythingIsThereAtOnce() {
        line.set(ZmanReminder.EVERY_DAY, TAIL, false);
        assertEquals("כל יום", line.lead());
        assertEquals(width(drawn(ZmanReminder.EVERY_DAY)), width(line));
    }
}
