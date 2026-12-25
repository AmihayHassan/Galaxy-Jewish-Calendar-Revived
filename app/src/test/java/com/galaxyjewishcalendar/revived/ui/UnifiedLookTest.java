package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** One title bar everywhere, a close button within thumb reach on the cards, and the event form rising like a card. */
@RunWith(RobolectricTestRunner.class)
public class UnifiedLookTest extends AppDriver {
    private void motionOn() throws Exception { ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f); }

    private <T extends View> List<T> all(Class<T> type, boolean shownOnly) {
        List<View> out = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), out);
        List<T> r = new ArrayList<>();
        for (View v : out) if (type.isInstance(v) && (!shownOnly || v.isShown())) r.add(type.cast(v));
        return r;
    }

    private TopBar shownBar() {
        List<TopBar> bars = all(TopBar.class, true);
        assertEquals("exactly one bar on show", 1, bars.size());
        return bars.get(0);
    }

    private static int top(View v, View root) {
        int[] a = new int[2], b = new int[2];
        v.getLocationInWindow(a);
        root.getLocationInWindow(b);
        return a[1] - b[1];
    }

    private TextView closeButton(Sheet sheet) {
        List<TextView> found = new ArrayList<>();
        for (TextView t : all(TextView.class, true)) if ("סגירה".contentEquals(t.getText())) found.add(t);
        assertEquals("one close button with the word on it", 1, found.size());
        return found.get(0);
    }

    private void assertCloseAtTheBottom(Sheet sheet) {
        TextView b = closeButton(sheet);
        int top = top(b, sheet);
        assertTrue("fully inside the card (bottom " + (top + b.getHeight()) + " of " + sheet.getHeight() + ")", top + b.getHeight() <= sheet.getHeight());
        assertTrue("in the lower part of the screen", top > sheet.getHeight() * 0.8f);
        assertTrue("wide and tall enough to hit: " + b.getWidth() + " x " + b.getHeight(), b.getHeight() >= 48 * activity.getResources().getDisplayMetrics().density - 1 && b.getWidth() > sheet.getWidth() / 2);
        tapView(b);
        idle();
        assertFalse("the button closes the card", sheet.isShowing());
    }

    @Test public void timesCardHasACloseButtonAtTheBottom() {
        launch();
        tapExact("זמני היום");
        idle();
        assertCloseAtTheBottom(all(Sheet.class, false).get(0));
    }

    @Test public void dayEventsCardHasACloseButtonAtTheBottom() {
        launch();
        tapExact("אירועי היום");
        idle();
        List<Sheet> shown = all(Sheet.class, true);
        assertEquals(1, shown.size());
        assertCloseAtTheBottom(shown.get(0));
    }

    /** The pill and the buttons at the end of a card's bar stand on the X's line. */
    private static void assertButtonsInTheCorner(TopBar bar, float dp) {
        assertTrue("something at the end", bar.getChildCount() > 2);
        for (int i = 2; i < bar.getChildCount(); i++) {
            View end = bar.getChildAt(i);
            assertEquals("child " + i + " centre from the top", TopBar.CARD_Y * dp, (end.getTop() + end.getBottom()) / 2f, 1f);
        }
    }

    @Test public void topBarsMatchOnCardAndPages() {
        launch();
        tapExact("זמני היום");
        idle();
        TopBar card = shownBar();
        back();
        tapExact("עוד");
        tapExact("הגדרות");
        idle();
        TopBar settings = shownBar();
        back();
        tapExact("אירוע חדש");
        idle();
        TopBar form = shownBar();
        for (TopBar b : new TopBar[] {settings, form}) {
            assertEquals("same title size", card.title().getTextSize(), b.title().getTextSize(), 0.01f);
            assertEquals("same button size", ((ViewGroup) card).getChildAt(0).getWidth(), ((ViewGroup) b).getChildAt(0).getWidth());
        }
        float dp = activity.getResources().getDisplayMetrics().density;
        assertEquals("a page's bar", 56 * dp, settings.getHeight(), 1f);
        // a card's bar is 20 dp taller: the buttons stand higher, near the corner, the title is on the same line
        assertEquals(TopBar.CARD_HEIGHT * dp, card.getHeight(), 1f);
        View x = ((ViewGroup) card).getChildAt(0);
        assertEquals("X centre from the top", TopBar.CARD_Y * dp, (x.getTop() + x.getBottom()) / 2f, 1f);
        assertEquals("X centre from the edge", TopBar.CARD_Y * dp, card.getWidth() - (x.getLeft() + x.getRight()) / 2f, 1f);
        TextView t = card.title();
        assertEquals("the title is in the middle of the card", card.getWidth() / 2f, (t.getLeft() + t.getRight()) / 2f, 1f);
        assertEquals("title centre from the top", TopBar.CARD_Y * dp, (t.getTop() + t.getPaddingTop() + t.getBottom() - t.getPaddingBottom()) / 2f, 1f);
        assertButtonsInTheCorner(card, dp);
        View bell = ((ViewGroup) card).getChildAt(2);
        assertEquals("the bell is the X's mirror", TopBar.CARD_Y * dp, (bell.getLeft() + bell.getRight()) / 2f, 1f);
        back();
        tapExact("אירועי היום"); // its "היום" pill is a text: it must not follow the title's baseline; it takes room at the end, and the title must still be in the middle
        idle();
        TopBar events = shownBar();
        assertButtonsInTheCorner(events, dp);
        assertEquals("events: the title is in the middle too", events.getWidth() / 2f, (events.title().getLeft() + events.title().getRight()) / 2f, 1f);
    }

    @Test public void newEventRisesFromTheBottomLikeACard() throws Exception {
        launch();
        motionOn();
        need("אירוע חדש", true, 0).performClick(); // a tap helper would idle and run the motion to its end
        EventForm form = all(EventForm.class, false).get(0);
        assertTrue("starts below its place, was " + form.getTranslationY(), form.getTranslationY() > 0);
        assertEquals("and not to the side", 0f, form.getTranslationX(), 0.5f);
        advance(600);
        assertEquals(0f, form.getTranslationY(), 0.5f);
        assertEquals(1f, form.getAlpha(), 0.01f);
    }

    @Test public void errorLineGrowsAndFadesInsteadOfJumping() throws Exception {
        launch();
        tapExact("אירוע חדש");
        idle();
        motionOn();
        TextView error = null;
        for (TextView tv : all(TextView.class, false)) if ("נדרשת כותרת".contentEquals(tv.getText())) error = tv;
        assertFalse("no error before saving", error.isShown());
        need("שמירה", true, 0).performClick(); // empty title; no idle, so the motion has only just started
        assertEquals(View.VISIBLE, error.getVisibility());
        assertTrue("starts transparent, was " + error.getAlpha(), error.getAlpha() < 0.5f);
        advance(600);
        assertEquals("ends fully shown", 1f, error.getAlpha(), 0.01f);
        assertEquals(ViewGroup.LayoutParams.WRAP_CONTENT, error.getLayoutParams().height);
        all(android.widget.EditText.class, true).get(0).setText("x"); // typing a title takes the message away
        assertEquals("still there at the start of the fade", View.VISIBLE, error.getVisibility());
        advance(600);
        assertEquals("gone at the end", View.GONE, error.getVisibility());
    }
}
