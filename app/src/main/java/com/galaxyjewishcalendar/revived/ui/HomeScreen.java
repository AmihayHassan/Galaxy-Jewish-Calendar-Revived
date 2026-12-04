package com.galaxyjewishcalendar.revived.ui;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.calendar.HolidayInfo;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode;
import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import com.galaxyjewishcalendar.revived.zmanim.MomentTimes;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.util.TimeZone;

/** The month screen: top bar, month/year bar, weekday row, day grid and the bottom card for the selected day. */
public final class HomeScreen extends LinearLayout {
    /** Screens and sheets that come in later phases. */
    public interface Host {
        void openTimes();
        void openEvents();
        void openMenu();
        void openNew();
        void openPicker();
        /** Events of that day, earliest first. */
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> eventsOn(LocalDate d);
        /** Every event, for the dots on the month grid (read once per month, not once per day). */
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> allEvents();
    }

    private final Context ctx;
    private final Prefs prefs;
    private Host host;
    private GeoLocation place = new GeoLocation("Jerusalem", 31.7683, 35.2137, 780, TimeZone.getDefault()); // placeholder until the place screen

    private Mode mode = Mode.HEBREW;
    private LocalDate today = LocalDate.now(), selected = today, anchor = MonthModel.monthStart(Mode.HEBREW, today);
    private int lastTier = -1;
    private long lastNav;

    private final TextView modeHeb, modeGreg, todayBtn, monthBtn, yearBtn;
    private final SwipeCard card;
    private final FrameLayout gridHost;
    private final View thumb;
    private final LinearLayout modeRow;
    private ValueAnimator toggleAnim;
    private int todayWanted = -1; // -1 = nothing shown yet (first render sets it without animation)
    private final TextView[] weekdays = new TextView[7];
    private MonthGrid grid, peek; // peek = the neighbour month during a swipe; they swap roles when a swipe commits
    private CellStyle style;
    private final TextView names, heb, greg, momentLabel, momentTime;
    private final LinearLayout momentRow, dateBlock;
    private final ImageView momentChevron;
    private final LinearLayout eventRow;
    private final TextView eventTitle, eventTime, eventMore;

    public HomeScreen(Context c, Prefs prefs) {
        super(c);
        this.ctx = c;
        this.prefs = prefs;
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.BG);

        // ---- top bar: switch | today | icons (today is centred between the two groups)
        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Colors.BAR);
        bar.setPadding(Ui.dpi(c, 4), 0, Ui.dpi(c, 12), 0);
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));

        LinearLayout start = new LinearLayout(c);
        start.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(start, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        FrameLayout sw = new FrameLayout(c);
        sw.setBackground(Ui.round(c, Colors.BG, 18));
        sw.setPadding(Ui.dpi(c, 3), Ui.dpi(c, 3), Ui.dpi(c, 3), Ui.dpi(c, 3));
        modeHeb = modePill("עברי", Mode.HEBREW);
        modeGreg = modePill("לועזי", Mode.GREGORIAN);
        // both pills get the width of the wider bold label, so one thumb fits either and the label font change never rewraps
        Paint bold = new Paint(modeHeb.getPaint());
        bold.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        int pillW = (int) Math.ceil(Math.max(bold.measureText("עברי"), bold.measureText("לועזי"))) + 2 * Ui.dpi(c, 10);
        thumb = new View(c);
        thumb.setBackground(Ui.round(c, Colors.SELECTED, 15));
        thumb.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        // a bare View with MATCH_PARENT inside a wrap_content frame takes all the height on offer (the whole bar), so the thumb gets the pill height by hand
        sw.addView(thumb, new FrameLayout.LayoutParams(pillW, Ui.dpi(c, 30), Gravity.CENTER_VERTICAL));
        modeRow = new LinearLayout(c);
        modeRow.addView(modeHeb, new LinearLayout.LayoutParams(pillW, LayoutParams.WRAP_CONTENT));
        modeRow.addView(modeGreg, new LinearLayout.LayoutParams(pillW, LayoutParams.WRAP_CONTENT));
        sw.addView(modeRow, new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        sw.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> syncToggle()); // thumb position comes from measured views, so RTL is right
        start.addView(sw);

        todayBtn = new TextView(c);
        todayBtn.setText("היום");
        todayBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        todayBtn.setTypeface(Typeface.DEFAULT_BOLD);
        todayBtn.setGravity(Gravity.CENTER);
        todayBtn.setMinHeight(Ui.dpi(c, 36));
        todayBtn.setPadding(Ui.dpi(c, 13), 0, Ui.dpi(c, 13), 0);
        todayBtn.setTextColor(Colors.ON_ACCENT);
        todayBtn.setBackground(Ui.round(c, Colors.ACCENT, 18));
        todayBtn.setContentDescription("חזרה להיום");
        todayBtn.setOnClickListener(v -> goToday());
        bar.addView(todayBtn, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, Ui.dpi(c, 36)));

        LinearLayout end = new LinearLayout(c);
        end.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        bar.addView(end, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        end.addView(iconButton(R.drawable.ic_times, "זמני היום", 44, Colors.WHITE, v -> host().openTimes()));
        end.addView(iconButton(R.drawable.ic_events, "אירועי היום", 44, Colors.WHITE, v -> host().openEvents()));
        end.addView(iconButton(R.drawable.ic_more, "עוד", 44, Colors.WHITE, v -> host().openMenu()));

        // ---- month / year bar
        LinearLayout nav = new LinearLayout(c);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.setPadding(Ui.dpi(c, 8), Ui.dpi(c, 14), Ui.dpi(c, 8), Ui.dpi(c, 10));
        addView(nav, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nav.addView(iconButton(R.drawable.ic_chev2_right, "שנה אחורה", 44, Colors.WHITE, v -> shiftYear(-1)));
        nav.addView(iconButton(R.drawable.ic_chev_right, "חודש אחורה", 44, Colors.WHITE, v -> shiftMonth(-1)));
        monthBtn = titleButton();
        yearBtn = titleButton();
        nav.addView(monthBtn, titleParams());
        nav.addView(yearBtn, titleParams());
        nav.addView(iconButton(R.drawable.ic_chev_left, "חודש קדימה", 44, Colors.WHITE, v -> shiftMonth(1)));
        nav.addView(iconButton(R.drawable.ic_chev2_left, "שנה קדימה", 44, Colors.WHITE, v -> shiftYear(1)));

        // ---- weekday row + grid
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(VERTICAL);
        body.setPadding(Ui.dpi(c, 3), 0, Ui.dpi(c, 3), Ui.dpi(c, 12));
        addView(body, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout wd = new LinearLayout(c);
        wd.setBackgroundColor(Colors.BAR);
        String[] letters = {"א׳", "ב׳", "ג׳", "ד׳", "ה׳", "ו׳", "ש׳"};
        for (int i = 0; i < 7; i++) {
            TextView t = new TextView(c);
            t.setText(letters[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            t.setTextColor(i == 5 ? Colors.FRIDAY_HEADER : i == 6 ? Colors.SATURDAY_HEADER : Colors.GRAY);
            t.setPadding(0, Ui.dpi(c, 6), 0, Ui.dpi(c, 6));
            t.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // each day cell already says its weekday
            weekdays[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(Ui.dpi(c, 1), 0, Ui.dpi(c, 2), 0);
            wd.addView(t, lp);
        }
        body.addView(wd, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        gridHost = new FrameLayout(c); // clips the neighbour month while it slides in
        grid = new MonthGrid(c);
        peek = new MonthGrid(c);
        grid.setOnDay(this::pickDay);
        peek.setOnDay(this::pickDay);
        peek.setVisibility(INVISIBLE); // INVISIBLE (not GONE) keeps it laid out; invisible views are skipped by touch and TalkBack
        gridHost.addView(grid, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        gridHost.addView(peek, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        LayoutParams gp = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1);
        gp.topMargin = Ui.dpi(c, 3);
        body.addView(gridHost, gp);

        // ---- bottom card
        eventRow = new LinearLayout(c);
        card = new SwipeCard(c, eventRow);
        card.setListener((dir, onRow) -> { if (onRow) pageEvent(dir); else pickDay(selected.plusDays(dir)); });
        GradientDrawable cardBg = new GradientDrawable();
        float r = Ui.dp(c, 24);
        cardBg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
        cardBg.setColor(Colors.CARD);
        cardBg.setStroke(Ui.dpi(c, 1), Colors.DIVIDER);
        card.setBackground(cardBg);
        card.setPadding(Ui.dpi(c, 20), Ui.dpi(c, 16), Ui.dpi(c, 20), Ui.dpi(c, 22));
        card.setClipToPadding(false);
        card.setClipChildren(false); // the next-event row slides up from below its slot
        addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.TOP);
        card.addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        dateBlock = new LinearLayout(c);
        dateBlock.setOrientation(VERTICAL);
        dateBlock.setClickable(true);
        dateBlock.setOnClickListener(v -> host().openTimes());
        row.addView(dateBlock, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));

        names = text(15, Colors.kindTint(""), Typeface.create("sans-serif-medium", Typeface.BOLD));
        names.setMinLines(ctx.getResources().getConfiguration().fontScale >= 1.5f ? 2 : 1); // the slot never changes height
        heb = text(24, Colors.WHITE, Typeface.DEFAULT_BOLD);
        greg = text(14, Colors.GRAY, Typeface.DEFAULT);
        dateBlock.addView(names);
        dateBlock.addView(heb);
        dateBlock.addView(greg);

        momentRow = new LinearLayout(c);
        momentRow.setGravity(Gravity.CENTER_VERTICAL);
        momentRow.setMinimumHeight(Ui.dpi(c, 32)); // reserved even on days without a line, so nothing jumps
        momentLabel = text(16, Colors.LINE, Typeface.create("sans-serif-medium", Typeface.BOLD));
        momentTime = text(16, Colors.LINE, Typeface.create("sans-serif-medium", Typeface.BOLD));
        momentTime.setTextDirection(View.TEXT_DIRECTION_LTR);
        momentTime.setPadding(0, 0, Ui.dpi(c, 6), 0); // right = start (the screen is always right to left; setPaddingRelative came out mirrored)
        momentChevron = new ImageView(c);
        momentChevron.setImageResource(R.drawable.ic_chev_left);
        momentChevron.setColorFilter(Colors.LINE);
        momentChevron.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        momentRow.addView(momentLabel);
        momentRow.addView(momentTime);
        momentRow.addView(momentChevron, new LinearLayout.LayoutParams(Ui.dpi(c, 18), Ui.dpi(c, 18)));
        LayoutParams mp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        mp.topMargin = Ui.dpi(c, 4);
        dateBlock.addView(momentRow, mp);

        ImageView plus = new ImageView(c);
        plus.setImageResource(R.drawable.ic_plus);
        plus.setColorFilter(Colors.ON_ACCENT);
        plus.setScaleType(ImageView.ScaleType.CENTER);
        plus.setBackground(Ui.ripple(c, Colors.ACCENT, 18));
        plus.setContentDescription("אירוע חדש");
        plus.setClickable(true);
        Ui.press(plus);
        plus.setOnClickListener(v -> host().openNew());
        row.addView(plus, new LinearLayout.LayoutParams(Ui.dpi(c, 56), Ui.dpi(c, 56)));

        // next-event row: slot is always reserved (invisible without events) so the card never changes height
        eventRow.setGravity(Gravity.CENTER_VERTICAL);
        eventRow.setMinimumHeight(Ui.dpi(c, 48));
        eventRow.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 6), Ui.dpi(c, 12), Ui.dpi(c, 6));
        eventRow.setBackground(Ui.ripple(c, Colors.BAR, 12));
        eventRow.setClickable(true);
        eventRow.setOnClickListener(v -> host().openEvents());
        View stripe = new View(c);
        stripe.setBackground(Ui.round(c, 0xFF8DBBF5, 2));
        eventRow.addView(stripe, new LinearLayout.LayoutParams(Ui.dpi(c, 4), LayoutParams.MATCH_PARENT));
        eventTitle = text(15, Colors.WHITE, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        eventTitle.setSingleLine(true);
        eventTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        eventTitle.setPadding(Ui.dpi(c, 10), 0, Ui.dpi(c, 10), 0);
        eventRow.addView(eventTitle, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        eventTime = text(14, Colors.MUTED, Typeface.DEFAULT);
        eventTime.setTextDirection(View.TEXT_DIRECTION_LTR);
        eventTime.setFontFeatureSettings("tnum");
        eventRow.addView(eventTime);
        eventMore = text(13, Colors.ON_ACCENT, Typeface.create("sans-serif-medium", Typeface.BOLD));
        eventMore.setBackground(Ui.round(c, Colors.ACCENT, 11));
        eventMore.setPadding(Ui.dpi(c, 9), Ui.dpi(c, 2), Ui.dpi(c, 9), Ui.dpi(c, 2));
        LinearLayout.LayoutParams moreP = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        moreP.setMarginStart(Ui.dpi(c, 8));
        eventRow.addView(eventMore, moreP);
        LayoutParams ep = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        ep.topMargin = Ui.dpi(c, 8);
        card.addView(eventRow, ep);
        eventRow.setAccessibilityDelegate(new View.AccessibilityDelegate() { // TalkBack: scroll forward/backward pages through the day's events
            @Override public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(v, info);
                if (card.paging()) { info.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD); info.addAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD); }
            }
            @Override public boolean performAccessibilityAction(View v, int action, android.os.Bundle args) {
                if (card.paging() && action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) { pageEvent(1); return true; }
                if (card.paging() && action == android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) { pageEvent(-1); return true; }
                return super.performAccessibilityAction(v, action, args);
            }
        });

        render(0);
    }

    public void setHost(Host h) { host = h; }

    private Host host() {
        if (host == null) throw new IllegalStateException("host not set");
        return host;
    }

    // ---------- small builders ----------
    private TextView modePill(String label, Mode m) {
        TextView t = new TextView(ctx);
        t.setText(label);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dpi(ctx, 10), 0, Ui.dpi(ctx, 10), 0);
        t.setMinHeight(Ui.dpi(ctx, 30));
        t.setOnClickListener(v -> setMode(m));
        return t;
    }

    private ImageView iconButton(int res, String description, int widthDp, int tint, OnClickListener l) {
        ImageView v = new ImageView(ctx);
        v.setImageResource(res);
        v.setColorFilter(tint);
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setContentDescription(description);
        v.setBackground(Ui.ripple(ctx, 0x00000000, 24));
        v.setClickable(true);
        Ui.press(v);
        v.setOnClickListener(l);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(ctx, widthDp), Ui.dpi(ctx, 48)));
        return v;
    }

    private TextView titleButton() {
        TextView t = new TextView(ctx);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setTextColor(Colors.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.ripple(ctx, Colors.CARD, 18));
        t.setClickable(true);
        t.setOnClickListener(v -> host().openPicker());
        return t;
    }

    private LinearLayout.LayoutParams titleParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 52), 1);
        p.setMargins(Ui.dpi(ctx, 3), 0, Ui.dpi(ctx, 3), 0);
        return p;
    }

    private TextView text(float sp, int color, Typeface face) {
        TextView t = new TextView(ctx);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(face);
        return t;
    }

    // ---------- actions ----------
    private void setMode(Mode m) {
        if (m == mode) return;
        mode = m;
        anchor = MonthModel.monthStart(mode, selected);
        animateToggle();
        if (gestureActive()) endGesture();
        MonthModel model = model();
        chrome(model);
        // fade-through: the grid content changes completely, so fade out, swap data, fade in
        grid.animate().cancel();
        if (!Motion.enabled(ctx)) { grid.setAlpha(1); grid.setModel(model, style); return; }
        grid.animate().alpha(0f).setDuration(Motion.GRID_OUT).setInterpolator(Motion.FAST_OUT_LINEAR_IN).withEndAction(() -> {
            grid.setModel(model(), style);
            grid.animate().alpha(1f).setDuration(Motion.GRID_IN).setInterpolator(Motion.LINEAR_OUT_SLOW_IN).start();
        }).start();
    }

    /** Jump to a day chosen elsewhere (date picker). */
    public void goTo(LocalDate d) { pickDay(d); }

    private void pickDay(LocalDate d) {
        cardDir = d.isAfter(selected) ? 1 : d.isBefore(selected) ? -1 : 0;
        selected = d;
        LocalDate a = MonthModel.monthStart(mode, d);
        int dir = a.equals(anchor) ? 0 : a.isAfter(anchor) ? 1 : -1;
        anchor = a;
        userTap = true;
        try { render(dir); } finally { userTap = false; cardDir = 0; }
    }

    private void shiftMonth(int dir) { land(MonthModel.shiftMonth(mode, anchor, dir), dir); }

    // Sideways swipe: the grid follows the finger and the neighbour month slides in beside it. The screen is right to left,
    // so a finger moving right is "forward" (like turning a Hebrew book): the next month comes in from the left.
    private float downX, downY, startTx;
    private boolean dragging;
    private int peekDir; // which neighbour the peek grid shows: +1 next, -1 previous, 0 none; it sits at -peekDir * width from the grid
    private ValueAnimator settler;
    private VelocityTracker velocity;

    private boolean downOnGrid; // a month swipe has to start on the calendar itself, not on the card or the title

    private boolean gestureActive() { return dragging || settler != null || peekDir != 0; }

    private void track(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && velocity != null) { velocity.recycle(); velocity = null; }
        if (velocity == null) velocity = VelocityTracker.obtain();
        velocity.addMovement(e);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        track(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getRawX(); downY = e.getRawY(); dragging = false;
                int[] at = new int[2];
                gridHost.getLocationOnScreen(at);
                downOnGrid = downX >= at[0] && downX <= at[0] + gridHost.getWidth() && downY >= at[1] && downY <= at[1] + gridHost.getHeight();
                if (downOnGrid && settler != null) { beginDrag(); return true; } // grabbed while settling
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                if (downOnGrid && Math.abs(dx) > ViewConfiguration.get(ctx).getScaledTouchSlop() && Math.abs(dx) > Math.abs(dy)) { beginDrag(); return true; }
                break;
            }
            default: break;
        }
        return false;
    }

    private void beginDrag() {
        if (settler != null) { settler.removeAllListeners(); settler.removeAllUpdateListeners(); settler.cancel(); settler = null; }
        grid.animate().cancel();
        grid.setAlpha(1);
        grid.setModel(model(), style); // a cancelled fade or slide may have left the grid half done
        startTx = grid.getTranslationX();
        dragging = true;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        track(e);
        if (!dragging) return super.onTouchEvent(e);
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_MOVE) drag(startTx + e.getRawX() - downX);
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            velocity.computeCurrentVelocity(1000);
            release(velocity.getXVelocity(), a == MotionEvent.ACTION_UP);
            velocity.recycle();
            velocity = null;
            dragging = false;
        }
        return true;
    }

    private void drag(float tx) {
        float w = grid.getWidth();
        tx = Math.max(-w, Math.min(w, tx));
        int side = tx > 0 ? 1 : tx < 0 ? -1 : 0;
        if (side != 0 && side != peekDir) showPeek(side);
        place(tx);
    }

    /** Grid at {@code tx}, the neighbour one width beyond it on the side the grid is moving away from. */
    private void place(float tx) {
        grid.setTranslationX(tx);
        peek.setTranslationX(tx - peekDir * grid.getWidth());
    }

    private void showPeek(int dir) {
        peekDir = dir;
        LocalDate a = MonthModel.shiftMonth(mode, anchor, dir);
        peek.setModel(withEventDots(MonthModel.build(mode, a, MonthModel.landOn(mode, a, selected), today)), style);
        peek.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        peek.setTranslationX(grid.getTranslationX() - dir * grid.getWidth()); // before it becomes visible
        peek.setVisibility(VISIBLE);
    }

    private void release(float vx, boolean allowCommit) {
        float tx = grid.getTranslationX(), w = grid.getWidth();
        int dir = tx > 0 ? 1 : tx < 0 ? -1 : 0;
        // distance counts from where this grab started (so grabbing a settling grid and letting go does not flip months)
        boolean far = (tx - startTx) * dir > Motion.COMMIT_FRACTION * w, fast = vx * dir > Ui.dp(ctx, Motion.FLING_DP);
        boolean commit = allowCommit && dir != 0 && dir == peekDir && (far || fast);
        if (commit) {
            tx -= dir * w; // the neighbour becomes the grid; start from where it is now
            commit(dir);
            place(tx);
        }
        float dist = Math.abs(tx);
        long ms = !commit ? Motion.SNAP_BACK
                : Math.max(Motion.SETTLE_MIN, Math.min(Motion.SETTLE_MAX, (long) (1000 * dist / Math.max(1f, vx * dir > 0 ? Math.abs(vx) : 0f))));
        if (!Motion.enabled(ctx) || dist == 0) { endGesture(); return; }
        ValueAnimator a = ValueAnimator.ofFloat(tx, 0f);
        a.setDuration(ms);
        a.setInterpolator(Motion.SETTLE);
        a.addUpdateListener(v -> place((float) v.getAnimatedValue()));
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) { settler = null; endGesture(); }
        });
        settler = a;
        a.start();
    }

    /** The swiped-to month becomes the current one: new state and chrome now, the grids just swap roles. */
    private void commit(int dir) {
        LocalDate a = MonthModel.shiftMonth(mode, anchor, dir);
        selected = MonthModel.landOn(mode, a, selected);
        anchor = a;
        MonthGrid t = grid; grid = peek; peek = t;
        peekDir = -dir; // the old month is now on the other side
        grid.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        peek.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        chrome(model());
    }

    /** Everything back to rest: grid centred, neighbour hidden, no running settle. */
    private void endGesture() {
        if (settler != null) { settler.removeAllListeners(); settler.removeAllUpdateListeners(); settler.cancel(); settler = null; }
        dragging = false;
        peekDir = 0;
        peek.setVisibility(INVISIBLE);
        peek.setTranslationX(0);
        grid.setTranslationX(0);
        grid.setAlpha(1);
    }

    private void shiftYear(int dir) { land(MonthModel.shiftYear(mode, anchor, dir), 0); } // year jumps only crossfade

    private void land(LocalDate newAnchor, int dir) {
        selected = MonthModel.landOn(mode, newAnchor, selected);
        anchor = newAnchor;
        render(dir);
    }

    private void goToday() {
        if (isTodayShown()) return;
        pickDay(today); // slides only when the month changes
    }

    private boolean isTodayShown() { return selected.equals(today) && anchor.equals(MonthModel.monthStart(mode, today)); }

    /** Call when the screen comes back: the day may have changed while the app was away. */
    public void refreshToday() {
        LocalDate now = LocalDate.now();
        if (!now.equals(today)) {
            boolean wasToday = selected.equals(today);
            today = now;
            if (wasToday) { selected = today; anchor = MonthModel.monthStart(mode, today); }
        }
        render(0);
    }

    public int tier() { return lastTier < 0 ? Tier.A : lastTier; }

    public Mode mode() { return mode; }

    public LocalDate selectedDate() { return selected; }

    public boolean isSelectedToday() { return selected.equals(today); }

    public GeoLocation place() { return place; }

    public void setPlace(GeoLocation g) { place = g; render(0); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { render(0); }

    /** Show the current state. {@code dir}: +1 next month, -1 previous, 0 no month slide. */
    public void render(int dir) {
        if (gestureActive()) endGesture();
        MonthModel m = model();
        grid.setModel(m, style);
        chrome(m);
        if (dir != 0) slideIn(dir);
    }

    /** Model of the current month; also refreshes the cell style (it depends on the screen height). */
    private MonthModel model() {
        float areaDp = getHeight() / ctx.getResources().getDisplayMetrics().density;
        float cell6 = areaDp > 0 ? Tier.cellHeightDp(areaDp) : 80f;
        int tier = Tier.of(cell6, lastTier);
        lastTier = tier;
        style = new CellStyle(tier, prefs.showOtherDate(), prefs.holidayStyle(), Tier.nudgeDp(cell6));
        return withEventDots(MonthModel.build(mode, anchor, selected, today));
    }

    /** Marks the days that have at least one event (the small corner dot). */
    private MonthModel withEventDots(MonthModel m) {
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> all = host == null ? java.util.Collections.emptyList() : host.allEvents();
        if (all.isEmpty()) return m;
        for (MonthModel.Cell c : m.cells) for (com.galaxyjewishcalendar.revived.events.Event e : all) if (e.occursOn(c.date)) { c.hasEvents = true; break; }
        return m;
    }

    /** Everything except the grid: titles, mode switch, today pill, bottom card. */
    private void chrome(MonthModel m) {
        monthBtn.setText(m.monthTitle);
        yearBtn.setText(m.yearTitle);
        syncToggle();
        syncToday(!isTodayShown());

        // bottom card; a tapped day cross-slides from the old text (a picture taken now) to the new
        android.graphics.Bitmap before = userTap && shownDay != null && !shownDay.equals(selected) ? Motion.snapshot(dateBlock) : null;
        HolidayInfo info = HolidayInfo.of(selected.getYear(), selected.getMonthValue(), selected.getDayOfMonth());
        names.setText(info.names.isEmpty() ? " " : String.join(" · ", info.names));
        names.setTextColor(Colors.kindTint(info.kind));
        heb.setText(MonthModel.hebrewFull(selected));
        greg.setText(MonthModel.dayName(selected) + " · " + MonthModel.gregorianFull(selected));
        dayChanged = userTap && Motion.enabled(ctx) && shownDay != null && !shownDay.equals(selected);
        shownDay = selected;
        ShabbatLine.Moment mo = ShabbatLine.of(selected.getYear(), selected.getMonthValue(), selected.getDayOfMonth());
        String time = mo == null ? "" : MomentTimes.time(mo, selected, place, prefs.candleMinutes());
        boolean hasLine = mo != null && !time.isEmpty();
        momentRow.setVisibility(hasLine ? VISIBLE : INVISIBLE);
        momentLabel.setText(hasLine ? mo.label : "");
        momentTime.setText(time);
        dateBlock.setContentDescription(MonthModel.dayName(selected) + ", " + MonthModel.hebrewFull(selected) + ". "
                + (hasLine ? mo.label + " בשעה " + time + ". " : "") + "פתיחת זמני היום");

        if (before != null && cardDir != 0) {
            float shift = Ui.dp(ctx, Motion.CARD_SHIFT_DP) * cardDir;
            Motion.ghost(dateBlock, before, shift, f -> { // the old picture fades out toward the later side while the new text arrives from the other
                for (int i = 0; i < dateBlock.getChildCount(); i++) { dateBlock.getChildAt(i).setAlpha(f); dateBlock.getChildAt(i).setTranslationX(-shift * (1 - f)); }
            });
        }

        renderNextEvent();
    }

    private LocalDate evDay;  // the day evIdx belongs to
    private int evIdx;        // which event of the day the row shows

    /** The row shows one event of the day: today the first that has not ended yet (else the last), other days the first; swiping the row pages through them. */
    private void renderNextEvent() {
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> evs = host == null ? java.util.Collections.emptyList() : host.eventsOn(selected);
        boolean animate = userTap && Motion.enabled(ctx);
        // the row stays on screen but shows another event (other day, or paged): its content cross-slides, the row itself stays put
        android.graphics.Bitmap before = cardDir != 0 && !evs.isEmpty() && rowTarget && eventRow.getVisibility() == VISIBLE ? rowContent() : null;
        if (evs.isEmpty()) { card.setPaging(false); setEventRow(false, animate); eventRow.setClickable(false); return; }
        if (!selected.equals(evDay)) {
            evDay = selected;
            evIdx = 0;
            if (selected.equals(today)) {
                java.time.LocalTime now = java.time.LocalTime.now();
                int nowMin = now.getHour() * 60 + now.getMinute();
                evIdx = evs.size() - 1;
                for (int i = 0; i < evs.size(); i++) {
                    com.galaxyjewishcalendar.revived.events.Event x = evs.get(i);
                    if ((x.repeat == com.galaxyjewishcalendar.revived.events.Event.Repeat.ONCE && x.end.isAfter(selected)) || x.endMin >= nowMin) { evIdx = i; break; }
                }
            }
        }
        evIdx = Math.min(evIdx, evs.size() - 1);
        com.galaxyjewishcalendar.revived.events.Event e = evs.get(evIdx);
        String title = e.title.isEmpty() ? "ללא כותרת" : e.title;
        String time = com.galaxyjewishcalendar.revived.events.Event.hhmm(e.startMin);
        eventRow.setClickable(true);
        eventTitle.setText(title);
        eventTime.setText(time);
        card.setPaging(evs.size() > 1);
        eventMore.setVisibility(evs.size() > 1 ? VISIBLE : GONE);
        eventMore.setText((evIdx + 1) + "/" + evs.size());
        eventRow.setContentDescription(evs.size() > 1
                ? "אירוע " + (evIdx + 1) + " מתוך " + evs.size() + ": " + title + ", " + time + ". החלקה לאירוע אחר. לחיצה לפתיחת כל האירועים"
                : "האירוע הבא: " + title + ", " + time + ". לחיצה לפתיחת כל האירועים");
        boolean stays = rowTarget;
        setEventRow(true, animate); // content first, then the row moves in
        if (before != null && stays) ghostRow(before);
    }

    /** Swipe on the event row: the previous or next event of the day (stops at the ends). */
    private void pageEvent(int dir) {
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> evs = host == null ? java.util.Collections.emptyList() : host.eventsOn(selected);
        int to = evIdx + dir;
        if (evs.size() < 2 || to < 0 || to >= evs.size()) return;
        evIdx = to;
        cardDir = dir;
        try { renderNextEvent(); } finally { cardDir = 0; }
    }

    // ---- bottom card motion (only for a day the user picked; a month swipe, rebuild or first draw changes it at once)
    private boolean userTap;       // set while a tapped/picked day is being shown
    private boolean rowTarget;     // where the event row is heading: shown or hidden
    private LocalDate shownDay;    // the day the bottom card shows now
    private boolean dayChanged;    // the picked day differs from the one shown: the card slides
    private int cardDir;           // +1 a later day (or next event), -1 an earlier one, 0 none: which side the new content comes from

    /** Shows or hides the next-event row. Its slot stays reserved (INVISIBLE), so only translation and alpha move, never the layout. A later day comes from the left, an earlier one from the right (the screen is right to left). */
    private void setEventRow(boolean show, boolean animate) {
        if (!animate) {
            eventRow.animate().cancel();
            eventRow.setTranslationX(0);
            eventRow.setAlpha(1f);
            eventRow.setVisibility(show ? VISIBLE : INVISIBLE);
            rowTarget = show;
            return;
        }
        if (show == rowTarget) return; // already there, or on its way
        rowTarget = show;
        eventRow.animate().cancel(); // a reversal continues from where the row is now
        float shift = Ui.dp(ctx, Motion.CARD_SHIFT_DP);
        if (show) {
            if (eventRow.getVisibility() != VISIBLE) { eventRow.setAlpha(0f); eventRow.setTranslationX(-cardDir * shift); }
            eventRow.setVisibility(VISIBLE);
            eventRow.animate().alpha(1f).translationX(0f).setDuration(Motion.ROW_IN).setInterpolator(Motion.FAST_OUT_SLOW_IN).start();
        } else {
            eventRow.animate().alpha(0f).translationX(cardDir * shift).setDuration(Motion.ROW_OUT).setInterpolator(Motion.FAST_OUT_SLOW_IN)
                    .withEndAction(() -> { if (!rowTarget) eventRow.setVisibility(INVISIBLE); }) // a stale end action must not hide a row that came back
                    .start();
        }
    }

    /** The row as it looks now, without its background (that stays where it is while the content changes). */
    private android.graphics.Bitmap rowContent() {
        android.graphics.drawable.Drawable bg = eventRow.getBackground();
        eventRow.setBackground(null);
        android.graphics.Bitmap b = Motion.snapshot(eventRow);
        eventRow.setBackground(bg);
        return b;
    }

    private void ghostRow(android.graphics.Bitmap before) {
        float shift = Ui.dp(ctx, Motion.CARD_SHIFT_DP) * cardDir;
        Motion.ghost(eventRow, before, shift, f -> {
            for (int i = 0; i < eventRow.getChildCount(); i++) { eventRow.getChildAt(i).setAlpha(f); eventRow.getChildAt(i).setTranslationX(-shift * (1 - f)); }
        });
    }

    private void syncToggle() {
        boolean heb = mode == Mode.HEBREW;
        for (TextView t : new TextView[] {modeHeb, modeGreg}) {
            boolean on = (t == modeHeb) == heb;
            t.setTypeface(Typeface.create("sans-serif-medium", on ? Typeface.BOLD : Typeface.NORMAL));
            t.setSelected(on);
            if (toggleAnim == null) t.setTextColor(on ? Colors.WHITE : Colors.GRAY);
        }
        if (toggleAnim == null) thumb.setTranslationX(thumbX(heb ? modeHeb : modeGreg));
        int h = modeHeb.getHeight(); // larger system fonts make the pills taller: the thumb follows
        if (h > 0 && thumb.getLayoutParams().height != h) { thumb.getLayoutParams().height = h; thumb.requestLayout(); }
    }

    private float thumbX(View pill) { return modeRow.getLeft() + pill.getLeft() - thumb.getLeft(); }

    /** Slide the thumb to the selected pill and cross-fade the two label colours; restarts from the current look if tapped mid-way. */
    private void animateToggle() {
        boolean heb = mode == Mode.HEBREW;
        TextView on = heb ? modeHeb : modeGreg, off = heb ? modeGreg : modeHeb;
        if (toggleAnim != null) toggleAnim.cancel();
        if (!Motion.enabled(ctx)) { toggleAnim = null; return; } // render() then sets the final look at once
        float x0 = thumb.getTranslationX(), x1 = thumbX(on);
        int on0 = on.getCurrentTextColor(), off0 = off.getCurrentTextColor();
        ArgbEvaluator ev = new ArgbEvaluator();
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(Motion.TOGGLE);
        a.setInterpolator(Motion.FAST_OUT_SLOW_IN);
        a.addUpdateListener(v -> {
            float f = (float) v.getAnimatedValue();
            thumb.setTranslationX(x0 + (x1 - x0) * f);
            on.setTextColor((int) ev.evaluate(f, on0, Colors.WHITE));
            off.setTextColor((int) ev.evaluate(f, off0, Colors.GRAY));
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) {
                if (toggleAnim == a) { toggleAnim = null; syncToggle(); }
            }
        });
        toggleAnim = a;
        a.start();
    }

    /** The "היום" pill exists only when it can act: fades and grows in when today is not shown, and shrinks out when it is. */
    private void syncToday(boolean want) {
        int w = want ? 1 : 0;
        if (w == todayWanted) return;
        boolean first = todayWanted < 0;
        todayWanted = w;
        todayBtn.animate().cancel(); // a reversal continues from the current alpha
        if (first || !Motion.enabled(ctx)) {
            todayBtn.setAlpha(w);
            todayBtn.setScaleX(1f);
            todayBtn.setScaleY(1f);
            todayBtn.setVisibility(want ? VISIBLE : INVISIBLE);
        } else if (want) {
            if (todayBtn.getVisibility() != VISIBLE) { todayBtn.setAlpha(0f); todayBtn.setScaleX(Motion.TODAY_SCALE); todayBtn.setScaleY(Motion.TODAY_SCALE); }
            todayBtn.setVisibility(VISIBLE);
            todayBtn.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(Motion.TODAY_IN).setInterpolator(Motion.LINEAR_OUT_SLOW_IN).start();
        } else {
            // INVISIBLE (not GONE) keeps the layout space and drops touch and TalkBack focus
            todayBtn.animate().alpha(0f).scaleX(Motion.TODAY_SCALE).scaleY(Motion.TODAY_SCALE).setDuration(Motion.TODAY_OUT).setInterpolator(Motion.FAST_OUT_LINEAR_IN)
                    .withEndAction(() -> todayBtn.setVisibility(INVISIBLE)).start();
        }
    }

    /** Month change by button: new month bound first, then a short slide + fade; fast repeated taps skip the animation. */
    private void slideIn(int dir) {
        long now = SystemClock.uptimeMillis();
        boolean quick = now - lastNav < 250;
        lastNav = now;
        grid.animate().cancel();
        if (!Motion.enabled(ctx) || quick) { grid.setTranslationX(0); grid.setAlpha(1); return; }
        grid.setTranslationX(-dir * grid.getWidth() * Motion.SHIFT_MONTH); // RTL: next month comes in from the left
        grid.setAlpha(0f);
        grid.animate().translationX(0).alpha(1f).setDuration(Motion.MONTH).setInterpolator(Motion.SETTLE).start();
    }
}
