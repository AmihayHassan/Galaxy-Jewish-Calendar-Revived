package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

/** The focus ring follows keyboard focus only: shown on a focused view, gone when focus leaves it or the view is hidden, never in touch mode. */
@RunWith(RobolectricTestRunner.class)
public class FocusRingTest {
    private boolean touch;

    private FrameLayout root(Activity a) {
        FrameLayout root = new FrameLayout(a) { @Override public boolean isInTouchMode() { return touch; } };
        a.setContentView(root);
        return root;
    }

    @Test public void ringFollowsKeyboardFocusAndLeavesWithIt() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = root(a);
        View first = new View(a), second = new View(a);
        root.addView(first, new FrameLayout.LayoutParams(100, 50));
        root.addView(second, new FrameLayout.LayoutParams(100, 50));
        FocusRing ring = new FocusRing(root);
        ring.onGlobalFocusChanged(null, first);
        assertTrue(ring.showing());
        assertFalse("only our ring, not the system's grey box", first.getDefaultFocusHighlightEnabled());
        second.setVisibility(View.GONE);
        ring.onGlobalFocusChanged(first, second);
        assertFalse("a hidden view gets none", ring.showing());
    }

    @Test public void ringLeavesWhenTheFocusedViewIsHiddenWithoutAFocusEvent() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = root(a);
        View v = new View(a);
        root.addView(v, new FrameLayout.LayoutParams(100, 50));
        FocusRing ring = new FocusRing(root);
        ring.onGlobalFocusChanged(null, v);
        assertTrue(ring.showing());
        v.setVisibility(View.GONE);
        ring.onGlobalLayout();
        assertFalse(ring.showing());
    }

    @Test public void touchNeverShowsTheRing() {
        Activity a = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = root(a);
        View v = new View(a);
        root.addView(v, new FrameLayout.LayoutParams(100, 50));
        touch = true;
        FocusRing ring = new FocusRing(root);
        ring.onGlobalFocusChanged(null, v);
        assertFalse(ring.showing());
    }
}
