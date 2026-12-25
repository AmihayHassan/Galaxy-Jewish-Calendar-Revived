package com.galaxyjewishcalendar.revived.ui;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.animation.PathInterpolator;

/**
 * The one gate for every animation. Motion is off when the system "remove animations" setting is on (animator duration
 * scale 0); then every change is an instant state change. Hand-written timers must call this too, they ignore the scale.
 */
public final class Motion {
    private Motion() {}

    // Durations in ms (expert panel: nothing above 250). Tuned on the real phone later.
    public static final long POP = 400, MORPH = 350, MONTH = 150, SHEET_OPEN = 200, SHEET_CLOSE = 150, SCREEN = 260, SCREEN_BACK = 200;
    public static final float SHIFT_SCREEN = 0.20f, SHIFT_MONTH = 0.25f, RISE = 0.25f;

    // Home screen: month-swipe settle (by release speed, clamped), snap back, today pill, mode toggle, grid fade-through.
    public static final long SETTLE_MIN = 120, SETTLE_MAX = 220, SNAP_BACK = 150, TODAY_IN = 170, TODAY_OUT = 130, TOGGLE = 140, GRID_OUT = 70, GRID_IN = 90;
    public static final float COMMIT_FRACTION = 0.25f, FLING_DP = 500, TODAY_SCALE = 0.8f;
    // Elements that appear and disappear: vertical, small, text never fades out.
    public static final long ROW_IN = 240, ROW_OUT = 200, SELECT_IN = 160, SELECT_OUT = 120, TEXT_IN = 120, SNACK_IN = 180, SNACK_OUT = 130, PRESS_IN = 80, PRESS_OUT = 120;
    public static final float TEXT_SHIFT_DP = 6, SNACK_SHIFT_DP = 24, PRESS_SCALE = 0.94f, TEXT_FROM_ALPHA = 0.55f, SELECT_FROM_SCALE = 0.92f;
    // Switches, option marks, sliding labels and the day change all use one ease-in-out curve; the day change is a small cross-slide.
    public static final long TAB_IN = 176, TAB_OUT = 144; // the weekly portion tab rises out of the card edge and sinks back into it
    public static final long PREVIEW = 420, CARD_IN = 260, CONTROL = 200, RESIZE = 260;
    public static final float CARD_SHIFT_DP = 32, LABEL_SHIFT_DP = 18;
    // The Material 3 easing curves: standard for things that move on screen, emphasized for things that enter or leave.
    public static final TimeInterpolator DECELERATE = new PathInterpolator(0f, 0f, 0f, 1f), // no overshoot
            STANDARD = new PathInterpolator(0.2f, 0f, 0f, 1f),
            EMPHASIZED_DECELERATE = new PathInterpolator(0.05f, 0.7f, 0.1f, 1f),
            EMPHASIZED_ACCELERATE = new PathInterpolator(0.3f, 0f, 0.8f, 0.15f);

    public static boolean enabled(Context c) { return ValueAnimator.areAnimatorsEnabled(); }

    /** Duration to use: the given one, or 0 (instant) when motion is off. */
    public static long duration(Context c, long ms) { return enabled(c) ? ms : 0; }

    /** Changes a line's text and lets it settle in (a few dp down, fading up); the same text, or motion off, changes nothing visible. */
    public static void swap(android.widget.TextView t, CharSequence s) { swap(t, s, 0); }

    /** As above; {@code dir} +1 / -1 (the day moved on / back) lets the new text arrive sideways from the side it came from instead. */
    public static void swap(android.widget.TextView t, CharSequence s, int dir) {
        if (s.toString().contentEquals(t.getText())) return;
        t.setText(s);
        if (!enabled(t.getContext())) return;
        float density = t.getResources().getDisplayMetrics().density;
        t.animate().cancel();
        t.setAlpha(TEXT_FROM_ALPHA);
        if (dir == 0) t.setTranslationY(-TEXT_SHIFT_DP * density);
        else t.setTranslationX(-dir * LABEL_SHIFT_DP * density);
        t.animate().alpha(1f).translationX(0).translationY(0).setDuration(TEXT_IN).setInterpolator(STANDARD).start();
    }

    private static final java.util.WeakHashMap<android.widget.TextView, ValueAnimator> TINTS = new java.util.WeakHashMap<>();

    /** The text colour eases to {@code color} (a control that becomes usable or not); the same colour, or motion off, changes nothing visible. */
    public static void tint(android.widget.TextView t, int color) {
        ValueAnimator running = TINTS.remove(t);
        if (running != null) running.cancel();
        int from = t.getCurrentTextColor();
        if (from == color) return;
        if (!enabled(t.getContext())) { t.setTextColor(color); return; }
        ValueAnimator a = ValueAnimator.ofArgb(from, color).setDuration(CONTROL);
        a.setInterpolator(STANDARD);
        a.addUpdateListener(v -> t.setTextColor((int) v.getAnimatedValue()));
        a.addListener(new android.animation.AnimatorListenerAdapter() { // the map must not keep the view (the listener holds it) once the colour has arrived
            @Override public void onAnimationEnd(android.animation.Animator x) { if (TINTS.get(t) == a) TINTS.remove(t); }
        });
        TINTS.put(t, a);
        a.start();
    }

    /**
     * A small mark (a badge) appears or goes: it fades and grows from, or shrinks to, a little under full size. It stays in the layout
     * (INVISIBLE), so what is beside it does not move. Motion off: it just shows or hides.
     */
    public static void pop(android.view.View v, boolean show) { pop(v, show, true); }

    /** As above; {@code animate} false shows or hides it at once (the first look of a screen). */
    public static void pop(android.view.View v, boolean show, boolean animate) {
        v.animate().cancel(); // a reversal continues from the current look; the end action of the cancelled move runs first
        if (!animate || !enabled(v.getContext())) {
            v.setAlpha(1f);
            v.setScaleX(1f);
            v.setScaleY(1f);
            v.setVisibility(show ? android.view.View.VISIBLE : android.view.View.INVISIBLE);
        } else if (show) {
            if (v.getVisibility() != android.view.View.VISIBLE) { v.setAlpha(0f); v.setScaleX(TODAY_SCALE); v.setScaleY(TODAY_SCALE); }
            v.setVisibility(android.view.View.VISIBLE);
            v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(TODAY_IN).setInterpolator(EMPHASIZED_DECELERATE).start();
        } else {
            v.animate().alpha(0f).scaleX(TODAY_SCALE).scaleY(TODAY_SCALE).setDuration(TODAY_OUT).setInterpolator(EMPHASIZED_ACCELERATE)
                    .withEndAction(() -> v.setVisibility(android.view.View.INVISIBLE)).start();
        }
    }

    /** A short value that changes in place (a count): the old text fades out as the new fades in, on the same spot, so nothing moves or jumps. */
    public static void swap(android.widget.TextSwitcher t, String s) {
        android.widget.TextView now = (android.widget.TextView) t.getCurrentView();
        if (now != null && s.contentEquals(now.getText())) return;
        if (!enabled(t.getContext())) { t.setCurrentText(s); return; }
        if (t.getInAnimation() == null) {
            android.view.animation.Animation in = new android.view.animation.AlphaAnimation(0f, 1f), out = new android.view.animation.AlphaAnimation(1f, 0f);
            for (android.view.animation.Animation a : new android.view.animation.Animation[] {in, out}) { a.setDuration(TEXT_IN); a.setInterpolator((android.view.animation.Interpolator) STANDARD); } // a PathInterpolator is both kinds
            t.setInAnimation(in);
            t.setOutAnimation(out);
        }
        t.setText(s);
    }

    private static final java.util.WeakHashMap<android.view.View, ValueAnimator> GHOSTS = new java.util.WeakHashMap<>();

    /** A picture of the view as it looks now (null when motion is off or the view has no size yet). Take it before changing the content. */
    public static android.graphics.Bitmap snapshot(android.view.View v) {
        if (!enabled(v.getContext()) || v.getWidth() == 0 || v.getHeight() == 0) return null;
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(v.getWidth(), v.getHeight(), android.graphics.Bitmap.Config.ARGB_8888);
        v.draw(new android.graphics.Canvas(b));
        return b;
    }

    /**
     * Cross-fade from the old look: {@code old} (a {@link #snapshot} taken before the change) is drawn over the host and fades out while
     * it drifts by {@code dx} px; {@code onFrame} gets 0..1 so the new content can fade and slide in at the same time.
     */
    public static void ghost(android.view.ViewGroup host, android.graphics.Bitmap old, float dx, java.util.function.Consumer<Float> onFrame) {
        ghost(host, old, dx, CARD_IN, false, onFrame);
    }

    /** As above with its own duration; {@code symmetric} fades the old look out in step with the new one fading in (a true cross-fade in place). */
    public static void ghost(android.view.ViewGroup host, android.graphics.Bitmap old, float dx, long ms, boolean symmetric, java.util.function.Consumer<Float> onFrame) {
        ValueAnimator prev = GHOSTS.remove(host);
        if (prev != null) prev.cancel();
        if (old == null) return;
        android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(host.getResources(), old);
        d.setBounds(0, 0, old.getWidth(), old.getHeight());
        host.getOverlay().add(d);
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(ms);
        a.setInterpolator(STANDARD);
        a.addUpdateListener(u -> {
            float f = (float) u.getAnimatedValue();
            d.setAlpha((int) (255 * Math.max(0f, symmetric ? 1 - f : 1 - 1.4f * f))); // the old look is gone a little before the new one has arrived
            d.setBounds((int) (dx * f), 0, (int) (dx * f) + old.getWidth(), old.getHeight());
            if (onFrame != null) onFrame.accept(f);
            host.invalidate();
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) {
                host.getOverlay().remove(d);
                if (GHOSTS.get(host) == a) GHOSTS.remove(host);
                if (onFrame != null) onFrame.accept(1f);
            }
        });
        GHOSTS.put(host, a);
        a.start();
    }

    /** The day change: the old picture fades out toward the later side while the new content arrives from the other (dir +1 later, -1 earlier). */
    public static void crossSlide(android.view.ViewGroup host, android.graphics.Bitmap before, int dir) {
        float shift = Ui.dp(host.getContext(), CARD_SHIFT_DP) * dir;
        ghost(host, before, shift, f -> {
            for (int i = 0; i < host.getChildCount(); i++) { host.getChildAt(i).setAlpha(f); host.getChildAt(i).setTranslationX(-shift * (1 - f)); }
        });
    }

    /** Show a screen layer: slides in a little from the start edge (right in RTL) while fading in. */
    public static void slideIn(Context c, android.view.View v, int parentWidth) {
        v.setVisibility(android.view.View.VISIBLE);
        v.animate().cancel();
        if (!enabled(c)) { v.setTranslationX(0); v.setAlpha(1); return; }
        v.setTranslationX(parentWidth * SHIFT_SCREEN);
        v.setAlpha(0f);
        v.animate().translationX(0).alpha(1f).setDuration(SCREEN).setInterpolator(STANDARD).start();
    }

    /** The height animation running on a view (a reveal or a glide): a new one takes over from it. */
    private static final java.util.WeakHashMap<android.view.View, ValueAnimator> HEIGHTS = new java.util.WeakHashMap<>();

    /** Stops the height animation running on {@code v}, if any, and returns it (its end is not run). */
    private static ValueAnimator stopHeight(android.view.View v) {
        ValueAnimator old = HEIGHTS.remove(v);
        if (old != null) old.cancel();
        return old;
    }

    /** Eases the height of {@code v}: {@code frame} gets each height; {@code end} runs after the last one (not when another animation took over). */
    private static void animateHeight(android.view.View v, int from, int to, long ms, java.util.function.IntConsumer frame, Runnable end) {
        ValueAnimator a = ValueAnimator.ofInt(from, to);
        a.setDuration(ms);
        a.setInterpolator(STANDARD);
        a.addUpdateListener(u -> { frame.accept((int) u.getAnimatedValue()); v.requestLayout(); });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled;
            @Override public void onAnimationCancel(android.animation.Animator x) { cancelled = true; }
            @Override public void onAnimationEnd(android.animation.Animator x) {
                if (cancelled) return;
                HEIGHTS.remove(v);
                v.getLayoutParams().height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
                end.run();
                v.requestLayout();
            }
        });
        HEIGHTS.put(v, a);
        a.start();
    }

    /**
     * Shows or hides a line (an error message) by growing / shrinking it and fading, so what is below it glides instead of jumping.
     * A line that stays shown glides to the size its (changed) text now needs.
     */
    public static void reveal(android.view.View v, boolean show) {
        if ((v.getVisibility() == android.view.View.VISIBLE) == show && HEIGHTS.get(v) == null) {
            if (show) glide(v, () -> { });
            return;
        }
        ValueAnimator old = stopHeight(v);
        android.view.View parent = (android.view.View) v.getParent();
        int room = parent == null ? 0 : parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
        // a view added a moment ago has no size yet: the first ancestor that has one gives the width to measure with
        for (android.view.View p = parent; p != null && room <= 0; p = p.getParent() instanceof android.view.View ? (android.view.View) p.getParent() : null) room = p.getWidth();
        if (!enabled(v.getContext()) || parent == null || room <= 0) {
            v.getLayoutParams().height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
            v.setAlpha(1f);
            v.setVisibility(show ? android.view.View.VISIBLE : android.view.View.GONE);
            return;
        }
        int shownNow = old != null && v.getLayoutParams().height >= 0 ? v.getLayoutParams().height : v.getHeight(); // where a reversed or repeated one carries on from
        v.getLayoutParams().height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(room, android.view.View.MeasureSpec.AT_MOST), android.view.View.MeasureSpec.UNSPECIFIED);
        int full = v.getMeasuredHeight();
        int from = old != null ? shownNow : (show ? 0 : full);
        if (show && v.getVisibility() != android.view.View.VISIBLE) { v.setAlpha(0f); v.setVisibility(android.view.View.VISIBLE); from = 0; }
        animateHeight(v, from, show ? full : 0, show ? ROW_IN : ROW_OUT, h -> {
            v.getLayoutParams().height = h;
            v.setAlpha(full == 0 ? 1f : Math.min(1f, h / (float) full));
        }, () -> {
            v.setAlpha(1f);
            if (!show) v.setVisibility(android.view.View.GONE);
        });
    }

    /** A short sideways shake: a key the field refused, so it is clear the key was heard. */
    public static void nudge(android.view.View f) {
        if (!enabled(f.getContext())) return;
        float d = Ui.dp(f.getContext(), 5);
        f.animate().cancel();
        f.animate().translationX(d).setDuration(45).withEndAction(() -> f.animate().translationX(-d).setDuration(60)
                .withEndAction(() -> f.animate().translationX(0).setDuration(45).start()).start()).start();
    }

    /**
     * Runs {@code change} (it alters what {@code v} wraps: a text gets shorter or longer) and lets the height of {@code v} glide from the
     * old value to the new one, so what is below it moves with it instead of jumping; {@code v} needs layout params and a parent that wraps it.
     */
    public static void glide(android.view.View v, Runnable change) {
        stopHeight(v);
        int from = v.getHeight();
        android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
        lp.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
        change.run();
        if (!enabled(v.getContext()) || from == 0 || v.getWidth() == 0) return;
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(v.getWidth(), android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.UNSPECIFIED);
        int to = v.getMeasuredHeight();
        if (to == from) { v.requestLayout(); return; } // the hand measure above left the children measured at other sizes than they are laid out at: measure them again
        lp.height = from;
        animateHeight(v, from, to, RESIZE, h -> lp.height = h, () -> { });
    }

    /** A full page that rises from the bottom, like the cards (travels a quarter of the height while fading in). */
    public static void riseIn(Context c, android.view.View v, int parentHeight) {
        v.setVisibility(android.view.View.VISIBLE);
        v.animate().cancel();
        if (!enabled(c)) { v.setTranslationY(0); v.setAlpha(1); return; }
        v.setTranslationY(parentHeight * RISE);
        v.setAlpha(0f);
        v.animate().translationY(0).alpha(1f).setDuration(CARD_IN).setInterpolator(STANDARD).start();
    }

    public static void riseOut(Context c, android.view.View v, int parentHeight) {
        v.animate().cancel();
        if (!enabled(c)) { v.setVisibility(android.view.View.GONE); return; }
        v.animate().translationY(parentHeight * RISE).alpha(0f).setDuration(SCREEN_BACK).setInterpolator(STANDARD)
                .withEndAction(() -> { v.setVisibility(android.view.View.GONE); v.setTranslationY(0); v.setAlpha(1f); }).start();
    }

    public static void slideOut(Context c, android.view.View v, int parentWidth) {
        v.animate().cancel();
        if (!enabled(c)) { v.setVisibility(android.view.View.GONE); return; }
        v.animate().translationX(parentWidth * SHIFT_SCREEN).alpha(0f).setDuration(SCREEN_BACK)
                .setInterpolator(STANDARD).withEndAction(() -> v.setVisibility(android.view.View.GONE)).start();
    }
}
