package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Bottom sheet over the whole screen: dark scrim (tap to close) and a rounded panel with a handle. One sheet at a time per instance.
 * Opens and closes with a short slide + fade (see {@link Motion}); with animations off it just appears.
 */
public final class Sheet extends FrameLayout {
    private static final int HANDLE_GAP = 8; // dp below the handle
    private final Context ctx;
    private final View scrim;
    private final LinearLayout panel;
    private final LinearLayout body;
    private final ScrollView scroll;
    private final TextView closeBtn; // optional wide button at the bottom (within thumb reach); body() turns it off, showCloseButton() on
    private LinearLayout.LayoutParams handleP; // the handle's margins: a title bar tucks up beside it (see headerBar)
    private final LinearLayout fixedTop; // content above the scrolling part that never scrolls away (a title); pulling down from it always closes
    private java.util.function.IntConsumer onSwipe; // sideways swipe on the content (+1 = finger moved right), set by whoever built it
    private boolean closing;
    private Runnable back; // content that stands on other content sets it, so Back returns there instead of closing
    private Object replaced; // the owner body() just cleared: claim() tells a redraw in place from new content
    private Object owner; // who put the current content in (see claim); body() starts fresh content, so it clears this

    public Sheet(Context c) {
        super(c);
        ctx = c;
        setVisibility(GONE);
        setClickable(true);

        scrim = new View(c);
        scrim.setBackgroundColor(Colors.SCRIM);
        scrim.setContentDescription("סגירה");
        scrim.setClickable(true);
        scrim.setOnClickListener(v -> dismiss());
        addView(scrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        panel = new Panel(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(Ui.topRound(c, Colors.SURFACE_CONTAINER, 28));
        panel.setClickable(true); // swallow taps so they do not reach the scrim
        View handle = new View(c);
        handle.setBackground(Ui.round(c, Colors.EDGE, 2));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(Ui.dpi(c, 36), Ui.dpi(c, 4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.topMargin = Ui.dpi(c, 12);
        hp.bottomMargin = Ui.dpi(c, HANDLE_GAP);
        handleP = hp;
        panel.addView(handle, hp);
        fixedTop = new LinearLayout(c);
        fixedTop.setOrientation(LinearLayout.VERTICAL);
        panel.addView(fixedTop, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        scroll = new ScrollView(c) {
            @Override protected void onMeasure(int w, int h) { // leave room for the close button, which is measured after this
                int size = MeasureSpec.getSize(h);
                if (closeBtn.getVisibility() == VISIBLE && MeasureSpec.getMode(h) == MeasureSpec.AT_MOST) h = MeasureSpec.makeMeasureSpec(Math.max(0, size - Ui.dpi(ctx, 68)), MeasureSpec.AT_MOST);
                super.onMeasure(w, h);
            }
        };
        scroll.setVerticalScrollBarEnabled(false);
        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dpi(c, 20), Ui.dpi(c, 4), Ui.dpi(c, 20), Ui.dpi(c, 24));
        body.setClipChildren(false); body.setClipToPadding(false); // a row may reach into the side padding (a press highlight wider than its content)
        scroll.addView(body, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        panel.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        closeBtn = new TextView(c);
        closeBtn.setText("סגירה");
        closeBtn.setTextSize(Type.TITLE);
        closeBtn.setTextColor(Colors.ON_SURFACE);
        closeBtn.setTypeface(Widgets.bold());
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setBackground(Ui.ripple(c, Colors.SURFACE_CONTAINER_HIGHEST, 24));
        closeBtn.setClickable(true);
        closeBtn.setVisibility(GONE);
        closeBtn.setOnClickListener(v -> dismiss());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(c, 48));
        cp.setMargins(Ui.dpi(c, 20), Ui.dpi(c, 8), Ui.dpi(c, 20), Ui.dpi(c, 12));
        panel.addView(closeBtn, cp);
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        addView(panel, pp);
    }

    /**
     * The column the content goes into. Asking for it means new content is coming, so any earlier owner is forgotten. A sheet that opens, or whose
     * content is taken over by another owner (see {@link #claim}), starts at the top; the same owner redrawing in place keeps its scroll position.
     */
    public LinearLayout body() {
        replaced = owner;
        owner = null; onSwipe = null; back = null; fixedTop.removeAllViews(); handleP.bottomMargin = Ui.dpi(ctx, HANDLE_GAP); closeBtn.setVisibility(GONE); scroll.setOnScrollChangeListener(null);
        if (!isShowing()) scroll.scrollTo(0, 0);
        return body;
    }

    /** Once laid out: when {@code row} (a child of body()) is below the first screenful, scrolls it to a third of the way down. */
    public void bringIntoView(View row) {
        getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                getViewTreeObserver().removeOnPreDrawListener(this);
                int h = scroll.getHeight();
                if (h > 0 && row.getBottom() > h) scroll.scrollTo(0, row.getTop() - h / 3);
                return true;
            }
        });
    }

    /** How far the content is scrolled. */
    public int scrollY() { return scroll.getScrollY(); }

    /** Calls {@code r} whenever the content scrolls (dropped when new content starts with body()). */
    public void onScroll(Runnable r) { scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> r.run()); }

    /** For this content only, {@link #onBack} runs {@code up} instead of closing. */
    public void setBack(Runnable up) { back = up; }

    /** The phone's Back button. */
    public void onBack() {
        if (back != null) back.run(); else dismiss();
    }

    /** Adds a wide "close" button at the bottom of this content (call after body()). */
    public void showCloseButton() { closeBtn.setVisibility(VISIBLE); }

    /**
     * Puts a card's title bar ({@link TopBar#cardSize}) at the very top of the card, so its X sits in the corner circle (see DESIGN.md, Layout) and the
     * handle stays between the buttons. The bar takes the handle's gap back, so nothing but the handle is above it.
     */
    public void headerBar(View bar) {
        handleP.bottomMargin = -Ui.dpi(ctx, 16); // the handle ends 16 dp down
        fixedTop.addView(bar);
    }

    /** The part above the scrolling content (emptied by body()). */
    public LinearLayout header() { return fixedTop; }

    /** Scrolls the content to {@code y} at once. */
    public void scrollBodyTo(int y) { scroll.scrollTo(0, y); }

    /** Lets the current content answer a sideways swipe (+1 = the finger moved right, -1 = left). New content (body()) starts without one. */
    public void setOnSwipe(java.util.function.IntConsumer l) { onSwipe = l; }

    /** Marks the content just built as belonging to {@code who}, so it can later tell whether it is still the one on show. */
    public void claim(Object who) {
        if (who != replaced) scroll.scrollTo(0, 0);
        owner = who;
    }

    /** True when the sheet is on show and its content is still the one {@code who} built. */
    public boolean isShowing(Object who) { return isShowing() && owner == who; }

    public boolean isShowing() { return getVisibility() == VISIBLE && !closing; }

    public void show() {
        if (isShowing()) return; // content was rebuilt in place
        closing = false;
        animate().cancel();
        panel.animate().cancel();
        scrim.animate().cancel();
        setVisibility(VISIBLE);
        if (!Motion.enabled(ctx)) { scrim.setAlpha(1); panel.setTranslationY(0); return; }
        scrim.setAlpha(0f);
        rise();
    }

    /**
     * One card leaves and the next one arrives: the panel slides down, {@code change} puts the new content in it, and it slides up from the
     * bottom, the scrim staying as it is. Asked again on the way down, the latest change wins; closing or pulling the panel drops it.
     */
    public void replace(Runnable change) {
        if (!isShowing() || !Motion.enabled(ctx)) { change.run(); return; }
        if (resize != null) resize.cancel();
        panel.animate().translationY(panel.getHeight()).setDuration(Motion.SHEET_CLOSE).setInterpolator(Motion.EMPHASIZED_ACCELERATE).withEndAction(() -> {
            change.run();
            rise();
        }).start();
    }

    /** The panel travels only its own height, measured before the first frame, with a soft stop: starting from a full screen away looked like a jolt. */
    private void rise() {
        panel.setTranslationY(ctx.getResources().getDisplayMetrics().heightPixels); // out of sight until measured
        getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                getViewTreeObserver().removeOnPreDrawListener(this);
                if (closing || getVisibility() != VISIBLE) return true;
                panel.setTranslationY(panel.getHeight());
                scrim.animate().alpha(1f).setDuration(Motion.SHEET_OPEN).setInterpolator(Motion.STANDARD).start();
                panel.animate().translationY(0).setDuration(Motion.SHEET_OPEN).setInterpolator(Motion.STANDARD).start();
                return true;
            }
        });
    }

    /**
     * The panel: never taller than 94 % of the screen; drag it down (from the top of its content) to close, release past a quarter of its
     * height or with a flick to dismiss, else it springs back; a sideways swipe goes to {@link #setOnSwipe}.
     */
    private final class Panel extends LinearLayout {
        private final int slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
        private float downX, downY, dragFrom;
        private int mode; // 0 undecided, 1 pulling down, 2 sideways
        private boolean fromTop; // the finger landed on the handle or the fixed header, not on the scrolling content
        private android.view.VelocityTracker vt;

        Panel(Context c) { super(c); }

        @Override protected void onMeasure(int w, int h) {
            int max = (int) (getResources().getDisplayMetrics().heightPixels * 0.94f);
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(Math.min(MeasureSpec.getSize(h), max), MeasureSpec.AT_MOST));
        }

        /** Follows every event of the gesture; true once it is a pull or a swipe. */
        private boolean track(android.view.MotionEvent e) {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = e.getRawX();
                    downY = e.getRawY();
                    fromTop = e.getY() < scroll.getTop();
                    mode = 0;
                    if (vt != null) vt.recycle();
                    vt = android.view.VelocityTracker.obtain();
                    track(vt, e);
                    return false;
                case android.view.MotionEvent.ACTION_MOVE: {
                    if (vt == null) return false;
                    track(vt, e);
                    float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                    if (mode == 0 && !closing) {
                        if (dy > slop && dy > Math.abs(dx) && (fromTop || scroll.getScrollY() == 0)) { mode = 1; dragFrom = e.getRawY(); animate().cancel(); }
                        else if (onSwipe != null && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy)) mode = 2;
                    }
                    if (mode == 1) {
                        float ty = Math.max(0f, e.getRawY() - dragFrom);
                        setTranslationY(ty);
                        scrim.setAlpha(1f - 0.8f * Math.min(1f, ty / Math.max(1, getHeight())));
                    }
                    return mode != 0;
                }
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL: {
                    boolean was = mode != 0;
                    if (vt != null && was) {
                        track(vt, e);
                        vt.computeCurrentVelocity(1000);
                        boolean up = e.getActionMasked() == android.view.MotionEvent.ACTION_UP;
                        if (mode == 1) {
                            if (up && (getTranslationY() > getHeight() * 0.25f || vt.getYVelocity() > Ui.dp(ctx, 700))) dismiss();
                            else springBack();
                        } else if (up && onSwipe != null) {
                            float dx = e.getRawX() - downX;
                            if (Math.abs(dx) > Sheet.this.getWidth() * 0.18f || Math.abs(vt.getXVelocity()) > Ui.dp(ctx, 500)) onSwipe.accept(dx > 0 ? 1 : -1);
                        }
                    }
                    if (vt != null) { vt.recycle(); vt = null; }
                    mode = 0;
                    return was;
                }
                default: return mode != 0;
            }
        }

        /** Speed is measured on screen coordinates: the panel moves with the finger, so its own coordinates barely change and would read as no speed. */
        private void track(android.view.VelocityTracker v, android.view.MotionEvent e) {
            android.view.MotionEvent c = android.view.MotionEvent.obtain(e);
            c.setLocation(e.getRawX(), e.getRawY());
            v.addMovement(c);
            c.recycle();
        }

        @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e) {
            boolean taking = track(e);
            return taking && e.getActionMasked() == android.view.MotionEvent.ACTION_MOVE;
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            track(e);
            return true;
        }

        private void springBack() {
            animate().cancel();
            scrim.animate().cancel();
            if (!Motion.enabled(ctx)) { setTranslationY(0); scrim.setAlpha(1f); return; }
            animate().translationY(0).setDuration(Motion.CONTROL).setInterpolator(Motion.STANDARD).start();
            scrim.animate().alpha(1f).setDuration(Motion.CONTROL).start();
        }
    }

    private android.animation.ValueAnimator resize;

    /** Height of the panel right now, or 0 when it is not on show: take it before the content is swapped, then pass it to {@link #resizeFrom}. */
    public int heightNow() { return isShowing() ? panel.getHeight() : 0; }

    /** The content was swapped and the panel wants another height: it slides from the old height to the new one instead of jumping. */
    public void resizeFrom(int h0) {
        if (resize != null) resize.cancel();
        if (h0 <= 0 || !isShowing() || !Motion.enabled(ctx) || getWidth() == 0) return;
        panel.measure(MeasureSpec.makeMeasureSpec(getWidth(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(getHeight(), MeasureSpec.AT_MOST));
        int h1 = panel.getMeasuredHeight();
        if (h1 == h0) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) panel.getLayoutParams();
        lp.height = h0;
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofInt(h0, h1);
        a.setDuration(Motion.RESIZE);
        a.setInterpolator(Motion.STANDARD);
        a.addUpdateListener(u -> { lp.height = (int) u.getAnimatedValue(); panel.requestLayout(); });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) { lp.height = LayoutParams.WRAP_CONTENT; panel.requestLayout(); }
        });
        resize = a;
        a.start();
    }

    boolean resizing() { return resize != null && resize.isRunning(); } // for tests

    public void dismiss() {
        if (getVisibility() != VISIBLE || closing) return;
        closing = true;
        if (resize != null) resize.cancel();
        Runnable done = () -> {
            if (!closing) return; // show() was called again while closing
            setVisibility(GONE);
            closing = false;
            owner = null;
            body.removeAllViews();
        };
        if (!Motion.enabled(ctx)) { done.run(); return; }
        scrim.animate().alpha(0f).setDuration(Motion.SHEET_CLOSE).start();
        panel.animate().translationY(panel.getHeight()).setDuration(Motion.SHEET_CLOSE).setInterpolator(Motion.STANDARD)
                .withEndAction(done).start();
    }
}
