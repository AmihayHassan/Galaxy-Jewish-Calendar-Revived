package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import com.galaxyjewishcalendar.revived.events.ZmanOffset;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** The picker's quick-minute chips keep their numbers in the middle (with motion on) after a chip is chosen. */
@RunWith(RobolectricTestRunner.class)
public class OffsetPickerTest {
    private OffsetPicker picker;
    private FrameLayout root;

    @Before public void motionOn() throws Exception {
        ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f);
        Context c = RuntimeEnvironment.getApplication();
        root = new FrameLayout(c);
        picker = new OffsetPicker(c);
        root.addView(picker, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        picker.set(new ZmanOffset(true, false, 10), false);
        layout();
    }

    private void layout() {
        root.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, 1000, root.getMeasuredHeight());
    }

    private int chipsChecked;

    /** A view's text is drawn from its measured size, so that must be the size it was laid out at. */
    private void checkLabels(View v) {
        if (v instanceof FillChip) {
            View label = ((ViewGroup) v).getChildAt(1);
            assertEquals("label width", label.getWidth(), label.getMeasuredWidth());
            assertEquals("label height", label.getHeight(), label.getMeasuredHeight());
            chipsChecked++;
        }
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) checkLabels(((ViewGroup) v).getChildAt(i));
    }

    @Test public void chipLabelsKeepTheirMeasuredSizeWhenAChipIsChosenWithMotionOn() {
        checkLabels(root);
        picker.set(new ZmanOffset(true, false, 15), true); // the already shown minutes glide by a hand measure that must not leave the labels at its sizes
        layout();
        chipsChecked = 0;
        checkLabels(root);
        assertTrue(chipsChecked == 5);
    }
}
