package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * The "already counted" line of the Omer card (owner's animation): a pill in the middle saying "כבר ספרתי"; once marked it draws in a little
 * to the left into "בעצם לא", the old label rolling up out of it and the new one up into its middle, while the line saying so rises beside it,
 * the two centered together. Taking the mark back runs the same in reverse.
 */
final class CountedRow extends FrameLayout {
    private static final int HEIGHT = 48; // dp: the same either way, so nothing below moves
    final boolean counted;
    private final FrameLayout pill;
    private final TextView label;
    private TextView said; // beside the pill, only while marked
    private final int wide, small, gap; // the pill unmarked and marked, and the room between it and the line
    private boolean moving;

    CountedRow(Context c, boolean counted, Runnable press) {
        super(c);
        this.counted = counted;
        label = Widgets.text(c, Type.TITLE, Colors.ON_SURFACE, Widgets.bold());
        label.setText(counted ? "בעצם לא" : "כבר ספרתי");
        label.setGravity(Gravity.CENTER);
        label.setMinHeight(Ui.dpi(c, HEIGHT));
        wide = (int) Math.ceil(label.getPaint().measureText("כבר ספרתי")) + Ui.dpi(c, 64);
        small = Math.max(Ui.dpi(c, HEIGHT), (int) Math.ceil(label.getPaint().measureText("בעצם לא")) + Ui.dpi(c, 40));
        gap = Ui.dpi(c, 16);
        if (counted) {
            said = Widgets.text(c, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
            said.setText(com.galaxyjewishcalendar.revived.events.ReminderReceiver.MARKED);
            said.setGravity(Gravity.RIGHT);
            addView(said, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.LEFT | Gravity.CENTER_VERTICAL));
        }
        pill = new FrameLayout(c);
        pill.setBackground(Widgets.ring(c, 0x00000000, Colors.OUTLINE, HEIGHT / 2f));
        pill.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getHeight() / 2f); }
        });
        pill.setClipToOutline(true); // a label rolling past the edge is cut there
        pill.setOnClickListener(v -> press.run());
        Ui.press(pill);
        pill.addView(label, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(pill, new LayoutParams(counted ? small : wide, LayoutParams.WRAP_CONTENT, Gravity.LEFT | Gravity.CENTER_VERTICAL));
    }

    /** Puts the pill (and its line) in the middle of a row {@code row} wide; a line too long for one breaks beside the pill. */
    private void place(int row) {
        LayoutParams p = (LayoutParams) pill.getLayoutParams();
        p.width = Math.min(row, counted ? small : wide);
        if (said == null) {
            p.leftMargin = (row - p.width) / 2;
            return;
        }
        LayoutParams s = (LayoutParams) said.getLayoutParams();
        s.width = Math.min(row - p.width - gap, (int) Math.ceil(said.getPaint().measureText(said.getText().toString())) + 1);
        p.leftMargin = (row - p.width - gap - s.width) / 2;
        s.leftMargin = p.leftMargin + p.width + gap;
    }

    @Override protected void onMeasure(int w, int h) {
        if (!moving) place(MeasureSpec.getSize(w));
        super.onMeasure(w, h);
    }

    /** Arrives from {@code old}, the line as it stood before the tap. */
    void morph(CountedRow old) {
        int from = old.pill.getWidth(), fromLeft = old.pill.getLeft(), row = old.getWidth();
        if (from == 0 || row == 0) return;
        place(row);
        LayoutParams at = (LayoutParams) pill.getLayoutParams();
        int to = at.width, toLeft = at.leftMargin;
        float h = Ui.dp(getContext(), HEIGHT) * (counted ? 1 : -1); // marking: the labels go up; taking back: down
        TextView leaving = old.label, gone = counted ? null : old.said;
        take(leaving, old.pill);
        pill.addView(leaving, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        if (gone != null) {
            take(gone, old);
            addView(gone, 0, gone.getLayoutParams()); // where it stood
        }
        moving = true;
        at.width = from;
        at.leftMargin = fromLeft;
        pill.setClickable(false); // a double tap must not take the mark straight back
        if (said != null) rise(said, 1);
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f).setDuration(Motion.MORPH);
        a.setInterpolator(Motion.STANDARD);
        a.addUpdateListener(u -> {
            float f = (float) u.getAnimatedValue();
            at.width = Math.round(from + (to - from) * f);
            at.leftMargin = Math.round(fromLeft + (toLeft - fromLeft) * f);
            pill.requestLayout();
            leaving.setTranslationY(-h * f);
            leaving.setAlpha(1 - f);
            label.setTranslationY(h * (1 - f));
            label.setAlpha(f);
            if (said != null) rise(said, 1 - Math.max(0, (f - 0.75f) / 0.25f)); // once the pill is out of its way
            if (gone != null) rise(gone, Math.min(1, f / 0.2f)); // gone before the pill reaches it
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) {
                pill.removeView(leaving);
                pill.setClickable(true);
                if (gone != null) removeView(gone);
                moving = false;
                requestLayout();
            }
        });
        a.start();
    }

    /** {@code away} 0 = in its place, 1 = a row lower and unseen. */
    private void rise(View v, float away) {
        v.setTranslationY(Ui.dp(getContext(), HEIGHT) * away);
        v.setAlpha(1 - away);
    }

    /** Lifts a view of the old line into this one, as decoration only. */
    private static void take(View v, ViewGroup from) {
        from.removeView(v);
        v.animate().cancel();
        v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
}
