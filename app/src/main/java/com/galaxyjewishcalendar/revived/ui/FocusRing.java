package com.galaxyjewishcalendar.revived.ui;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

/** A ring around the view that has keyboard (or switch) focus, so it can be seen where the finger is not. Never shown while using touch. */
public final class FocusRing implements ViewTreeObserver.OnGlobalFocusChangeListener, ViewTreeObserver.OnScrollChangedListener, ViewTreeObserver.OnGlobalLayoutListener {
    private static final int WIDTH_DP = 3, GAP_DP = 2, MAX_RADIUS_DP = 16;
    private final ViewGroup root;
    private final GradientDrawable ring = new GradientDrawable();
    private final int gap, maxRadius;
    private View focused;
    private boolean showing;

    public static void install(ViewGroup root) {
        FocusRing r = new FocusRing(root);
        root.getViewTreeObserver().addOnGlobalFocusChangeListener(r);
        root.getViewTreeObserver().addOnScrollChangedListener(r);
        root.getViewTreeObserver().addOnGlobalLayoutListener(r);
    }

    FocusRing(ViewGroup root) {
        this.root = root;
        gap = Ui.dpi(root.getContext(), GAP_DP);
        maxRadius = Ui.dpi(root.getContext(), MAX_RADIUS_DP);
        ring.setColor(Color.TRANSPARENT);
    }

    @Override public void onGlobalFocusChanged(View old, View now) {
        if (now != null) now.setDefaultFocusHighlightEnabled(false); // the ring replaces the grey box the system draws
        focused = root.isInTouchMode() ? null : now;
        place();
    }

    @Override public void onScrollChanged() { if (showing) place(); }

    /** The focused view moved, shrank or went away without a focus event (a row that collapses). */
    @Override public void onGlobalLayout() { if (showing) place(); }

    boolean showing() { return showing; }

    private void place() {
        if (focused == null || !focused.isShown()) {
            if (showing) root.getOverlay().remove(ring);
            showing = false;
            return;
        }
        int[] at = new int[2], base = new int[2];
        focused.getLocationInWindow(at);
        root.getLocationInWindow(base);
        int l = at[0] - base[0] - gap, t = at[1] - base[1] - gap;
        int w = focused.getWidth() + 2 * gap, h = focused.getHeight() + 2 * gap;
        ring.setStroke(Ui.dpi(root.getContext(), WIDTH_DP), Colors.ON_SURFACE);
        ring.setCornerRadius(Math.min(h / 2f, maxRadius));
        ring.setBounds(l, t, l + w, t + h);
        if (!showing) root.getOverlay().add(ring);
        showing = true;
        root.invalidate();
    }
}
