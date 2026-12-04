package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * Bottom sheet over the whole screen: dark scrim (tap to close) and a rounded panel with a handle. One sheet at a time per instance.
 * Opens and closes with a short slide + fade (see {@link Motion}); with animations off it just appears.
 */
public final class Sheet extends FrameLayout {
    private final Context ctx;
    private final View scrim;
    private final LinearLayout panel;
    private final LinearLayout body;
    private Runnable onDismiss;
    private boolean closing;
    private Object owner; // who put the current content in (see claim); body() starts fresh content, so it clears this

    public Sheet(Context c) {
        super(c);
        ctx = c;
        setVisibility(GONE);
        setClickable(true);

        scrim = new View(c);
        scrim.setBackgroundColor(0x8C000000);
        scrim.setContentDescription("סגירה");
        scrim.setClickable(true);
        scrim.setOnClickListener(v -> dismiss());
        addView(scrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        panel = new LinearLayout(c) {
            @Override protected void onMeasure(int w, int h) { // never taller than 94 % of the screen
                int max = (int) (getResources().getDisplayMetrics().heightPixels * 0.94f);
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(Math.min(MeasureSpec.getSize(h), max), MeasureSpec.AT_MOST));
            }
        };
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(Ui.topRound(c, Colors.CARD, 28));
        panel.setClickable(true); // swallow taps so they do not reach the scrim
        View handle = new View(c);
        handle.setBackground(Ui.round(c, 0xFF3D424D, 2));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Ui.dpi(c, 36), Ui.dpi(c, 4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.topMargin = Ui.dpi(c, 12);
        hp.bottomMargin = Ui.dpi(c, 8);
        panel.addView(handle, hp);
        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dpi(c, 20), Ui.dpi(c, 4), Ui.dpi(c, 20), Ui.dpi(c, 24));
        scroll.addView(body, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        panel.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        addView(panel, pp);
    }

    /** The column the content goes into. Asking for it means new content is coming, so any earlier owner is forgotten. */
    public LinearLayout body() { owner = null; return body; }

    /** Marks the content just built as belonging to {@code who}, so it can later tell whether it is still the one on show. */
    public void claim(Object who) { owner = who; }

    /** True when the sheet is on show and its content is still the one {@code who} built. */
    public boolean isShowing(Object who) { return isShowing() && owner == who; }

    public boolean isShowing() { return getVisibility() == VISIBLE && !closing; }

    public void setOnDismiss(Runnable r) { onDismiss = r; }

    public void show() {
        if (isShowing()) return; // content was rebuilt in place
        closing = false;
        animate().cancel();
        panel.animate().cancel();
        scrim.animate().cancel();
        setVisibility(VISIBLE);
        if (!Motion.enabled(ctx)) { scrim.setAlpha(1); panel.setTranslationY(0); return; }
        // The panel travels only its own height, measured before the first frame, with a soft stop: starting from a full screen away looked like a jolt.
        scrim.setAlpha(0f);
        panel.setTranslationY(ctx.getResources().getDisplayMetrics().heightPixels); // out of sight until measured
        getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                getViewTreeObserver().removeOnPreDrawListener(this);
                if (closing || getVisibility() != VISIBLE) return true;
                panel.setTranslationY(panel.getHeight());
                scrim.animate().alpha(1f).setDuration(Motion.SHEET_OPEN).setInterpolator(Motion.LINEAR_OUT_SLOW_IN).start();
                panel.animate().translationY(0).setDuration(Motion.SHEET_OPEN).setInterpolator(Motion.LINEAR_OUT_SLOW_IN).start();
                return true;
            }
        });
    }

    public void dismiss() {
        if (getVisibility() != VISIBLE || closing) return;
        closing = true;
        Runnable done = () -> {
            if (!closing) return; // show() was called again while closing
            setVisibility(GONE);
            closing = false;
            owner = null;
            body.removeAllViews();
            if (onDismiss != null) onDismiss.run();
        };
        if (!Motion.enabled(ctx)) { done.run(); return; }
        scrim.animate().alpha(0f).setDuration(Motion.SHEET_CLOSE).start();
        panel.animate().translationY(panel.getHeight()).setDuration(Motion.SHEET_CLOSE).setInterpolator(new AccelerateInterpolator())
                .withEndAction(done).start();
    }
}
