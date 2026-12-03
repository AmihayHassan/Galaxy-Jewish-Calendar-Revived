package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Message bar at the bottom ("deleted: ..." with an undo button). Stays 6 seconds; nothing blocks the screen. */
public final class Snack extends FrameLayout {
    private final LinearLayout bar;
    private final TextView message, undo;
    private final Runnable hide = this::hideNow;
    private Runnable onUndo;

    public Snack(Context c) {
        super(c);
        setVisibility(GONE);
        bar = Widgets.row(c);
        bar.setBackground(Ui.round(c, 0xFF2E3440, 16));
        bar.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 4), Ui.dpi(c, 4), Ui.dpi(c, 4));
        message = Widgets.text(c, 15, Colors.WHITE, Typeface.DEFAULT);
        message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        bar.addView(message, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        undo = Widgets.text(c, 15, Colors.ACCENT, Widgets.bold());
        undo.setText("ביטול");
        undo.setGravity(Gravity.CENTER);
        undo.setMinWidth(Ui.dpi(c, 72));
        undo.setMinHeight(Ui.dpi(c, 48));
        undo.setClickable(true);
        undo.setOnClickListener(v -> { Runnable r = onUndo; hideNow(); if (r != null) r.run(); });
        bar.addView(undo);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        lp.setMargins(Ui.dpi(c, 12), 0, Ui.dpi(c, 12), Ui.dpi(c, 12));
        addView(bar, lp);
    }

    /** Show a message; {@code onUndo} null hides the undo button. */
    public void show(String text, Runnable onUndo) {
        this.onUndo = onUndo;
        message.setText(text);
        undo.setVisibility(onUndo == null ? View.GONE : View.VISIBLE);
        removeCallbacks(hide);
        setVisibility(VISIBLE);
        bar.setAlpha(Motion.enabled(getContext()) ? 0f : 1f);
        if (Motion.enabled(getContext())) bar.animate().alpha(1f).setDuration(Motion.FADE).start();
        postDelayed(hide, 6000);
    }

    private void hideNow() {
        removeCallbacks(hide);
        onUndo = null;
        setVisibility(GONE);
    }
}
