package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import java.time.Duration;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** Nothing changes height with a jump: reveal and glide start from the height on show, carry on when turned round, and end as plain wrap-content (a motion cannot be sampled in the middle, as in ControlMotionTest). */
@RunWith(RobolectricTestRunner.class)
public class HeightMotionTest {
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    /** A line whose height is whatever {@code wants} says, like a text that wraps to more or fewer lines. */
    private static final class Line extends View {
        private int wants;

        void wants(int h) { wants = h; requestLayout(); } // as a text change does

        Line(Context c, int wants) { super(c); this.wants = wants; }

        @Override protected void onMeasure(int w, int h) {
            int lp = getLayoutParams().height;
            setMeasuredDimension(MeasureSpec.getSize(w), lp >= 0 ? lp : wants);
        }
    }

    private LinearLayout column;

    @Before public void motionOn() throws Exception {
        ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f);
        Context c = RuntimeEnvironment.getApplication();
        column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
    }

    private Line line(int wants, int visibility) {
        Line v = new Line(RuntimeEnvironment.getApplication(), wants);
        v.setVisibility(visibility);
        column.addView(v, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, WRAP));
        layout();
        return v;
    }

    private void layout() {
        column.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        column.layout(0, 0, 1000, column.getMeasuredHeight());
    }

    private void advance(long ms) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)); }

    private static int heightParam(View v) { return v.getLayoutParams().height; }

    @Test public void aLineGrowsFromNothingAndEndsAsPlainWrap() {
        Line v = line(100, View.GONE);
        Motion.reveal(v, true);
        assertEquals(View.VISIBLE, v.getVisibility());
        assertEquals("starts at no height", 0, heightParam(v));
        advance(1000);
        assertEquals(WRAP, heightParam(v));
        assertEquals(1f, v.getAlpha(), 0f);
    }

    @Test public void aLineFoldsAwayAndEndsGoneAsPlainWrap() {
        Line v = line(100, View.VISIBLE);
        Motion.reveal(v, false);
        assertEquals("starts at its own height", 100, heightParam(v));
        advance(1000);
        assertEquals(View.GONE, v.getVisibility());
        assertEquals(WRAP, heightParam(v));
    }

    @Test public void aRevealTurnedRoundCarriesOnFromTheHeightItHadNotFromWrap() {
        Line v = line(100, View.VISIBLE);
        Motion.reveal(v, false);
        Motion.reveal(v, true); // shown again before it was folded: no snap to nothing or to full
        assertEquals(100, heightParam(v));
        advance(1000);
        assertEquals(View.VISIBLE, v.getVisibility());
        assertEquals(WRAP, heightParam(v));
        assertEquals(1f, v.getAlpha(), 0f);
    }

    @Test public void aShownLineWhoseTextChangesGlidesToTheNewHeight() {
        Line v = line(100, View.VISIBLE);
        v.wants(200); // the holiday line that now wraps to two lines
        Motion.reveal(v, true);
        assertEquals("starts at the old height, not the new one", 100, heightParam(v));
        advance(1000);
        assertEquals(WRAP, heightParam(v));
        layout();
        assertEquals(200, v.getHeight());
    }

    @Test public void glideStartsAtTheOldHeightAndEndsAsPlainWrap() {
        Line v = line(200, View.VISIBLE);
        Motion.glide(v, () -> v.wants(80));
        assertEquals(200, heightParam(v));
        advance(1000);
        assertEquals(WRAP, heightParam(v));
    }

    @Test public void aRevealAfterAGlideDoesNotFightIt() {
        Line v = line(200, View.VISIBLE);
        Motion.glide(v, () -> v.wants(80));
        Motion.reveal(v, false); // one animation at a time: the glide's end must not reset the height in the middle of the fold
        advance(1000);
        assertEquals(View.GONE, v.getVisibility());
        assertEquals(WRAP, heightParam(v));
        assertEquals(1f, v.getAlpha(), 0f);
    }

    @Test public void theWheelTakesTheShortWayRoundAndStandsStillOnNoChange() {
        assertEquals(-1, TimeSheet.way(0, 23, 24)); // 0 -> 23: back one
        assertEquals(1, TimeSheet.way(23, 0, 24));
        assertEquals(0, TimeSheet.way(5, 5, 24));
        assertEquals(1, TimeSheet.way(50, 5, 60));
        assertEquals(-1, TimeSheet.way(5, 50, 60));
    }
}
