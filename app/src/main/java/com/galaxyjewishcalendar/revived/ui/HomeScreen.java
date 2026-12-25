package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.zmanim.RestTimes;
import com.galaxyjewishcalendar.revived.calendar.HolidayInfo;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.zmanim.RestTimes;
import com.galaxyjewishcalendar.revived.calendar.Omer;
import com.galaxyjewishcalendar.revived.calendar.WeekPortion;
import com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode;
import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import com.galaxyjewishcalendar.revived.zmanim.MomentTimes;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;

/** The month screen: top bar, month/year bar, weekday row, day grid and the bottom card for the selected day. */
public final class HomeScreen extends LinearLayout {
    /** Screens and sheets that come in later phases. */
    public interface Host {
        void openTimes();
        /** The Omer card of the selected day. */
        void openOmer();
        void openEvents();
        void openMenu();
        void openNew();
        void openPicker();
        /** Events of that day, earliest first. */
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> eventsOn(LocalDate d);
        /** Every event, for the dots on the month grid (read once per month, not once per day). */
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> allEvents();
    }

    private static final float PILL_OVER_DP = 7.5f; // how far the portion pill reaches above the card's top edge
    private static final int PLUS_DP = 56; // the "+" button, a 32 dp glyph inside
    private static final int PLUS_R_DP = 52; // its corner circle (see DESIGN.md, Layout): 8 dp more than the sheets' 44, because the portion tab takes the top edge and its foot must clear the button
    private LinearLayout.LayoutParams plusP;
    private OmerBadge omer;
    private static final int MIN_TOP_DP = 22; // the card's top padding at the least
    private static final float PILL_FLARE_DP = 6; // the curve at each foot of the pill, where it meets the card's border
    private final Context ctx;
    private final Prefs prefs;
    private Host host;
    private GeoLocation place = new GeoLocation("Jerusalem", 31.7683, 35.2137, 780, java.time.ZoneId.systemDefault()); // placeholder until the place screen

    private Mode mode;
    private LocalDate today = Today.date(), selected = today, anchor; // today: the day the grid marks
    private LocalDate civil = today; // the clock's own date: the Hebrew one is already ahead of it from nightfall to midnight
    private boolean night;
    private final Runnable turn = this::refreshToday; // at nightfall and at midnight, with the app open

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(turn); // a screen that was replaced must not stay in memory until tonight
        super.onDetachedFromWindow();
    }
    private int lastTier = -1;
    private long lastNav;

    private final TextView todayBtn, monthBtn, yearBtn;
    private final SwipeCard card;
    private final FrameLayout gridHost;
    private final MonthSwipe swipe;
    private final Segmented modeSwitch;
    private int todayWanted = -1; // -1 = nothing shown yet (first render sets it without animation)
    /** A neighbour month built in the background while the screen is idle, so a swipe only has to show it. */
    private static final class Ahead {
        final Mode mode; final LocalDate anchor, selected, today; final java.util.concurrent.Future<MonthModel> model;
        Ahead(Mode mode, LocalDate anchor, LocalDate selected, LocalDate today, java.util.concurrent.Future<MonthModel> model) {
            this.mode = mode; this.anchor = anchor; this.selected = selected; this.today = today; this.model = model;
        }
    }
    private static final java.util.concurrent.ExecutorService BUILDER = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(() -> { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND); r.run(); }, "month-ahead");
        t.setDaemon(true);
        return t;
    });
    private final Ahead[] ahead = new Ahead[2]; // [0] previous month, [1] next month, of the month on screen
    private MonthModel peekModel;               // what the peek grid shows, reused when the swipe commits
    private boolean fading;                     // a mode-switch fade is running: the grid still shows the old model
    private MonthGrid grid, peek; // peek = the neighbour month during a swipe; they swap roles when a swipe commits
    private CellStyle style;
    private final TextView names, heb, greg;
    private final LinearLayout dateBlock;
    private final MomentLine moment; // the day's start or end; a fast day has both, side by side
    private int pillWanted = -1; // 1 the pill is (or is becoming) shown, 0 hidden, -1 not decided yet
    private final SlideLabel pill; // the week's Torah portion, at the top of the card

    private final LinearLayout eventRow;
    private final TextView eventTitle, eventTime, eventMore;

    public HomeScreen(Context c, Prefs prefs) {
        super(c);
        this.ctx = c;
        this.prefs = prefs;
        mode = prefs.gregorian() ? Mode.GREGORIAN : Mode.HEBREW;
        anchor = MonthModel.monthStart(mode, today);
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.SURFACE);
        setWillNotDraw(false); // onDraw: the high-contrast sheet under the grid and the card

        // ---- top bar: switch | today | icons (today is centred between the two groups)
        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Colors.BAR);
        bar.setPadding(Ui.dpi(c, 4), 0, Ui.dpi(c, 12), 0);
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));

        LinearLayout start = new LinearLayout(c);
        start.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(start, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        modeSwitch = new Segmented(c, new String[] {"עברי", "לועזי"}, 30, Type.SMALL, 3, true, Motion.TOGGLE);
        modeSwitch.select(mode == Mode.HEBREW ? 0 : 1, false);
        modeSwitch.setOnPick(i -> setMode(i == 0 ? Mode.HEBREW : Mode.GREGORIAN));
        start.addView(modeSwitch);

        todayBtn = Widgets.todayPill(c, 48, this::goToday);
        bar.addView(todayBtn, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, Ui.dpi(c, 48)));

        LinearLayout end = new LinearLayout(c);
        end.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        bar.addView(end, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        end.addView(iconButton(R.drawable.ic_times, "זמני היום", 48, Colors.ON_SURFACE, v -> host().openTimes()));
        end.addView(iconButton(R.drawable.ic_events, "אירועי היום", 48, Colors.ON_SURFACE, v -> host().openEvents()));
        end.addView(iconButton(R.drawable.ic_more, "עוד", 48, Colors.ON_SURFACE, v -> host().openMenu()));

        // ---- month / year bar
        LinearLayout nav = new LinearLayout(c);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.setPadding(Ui.dpi(c, 8), Ui.dpi(c, 14), Ui.dpi(c, 8), Ui.dpi(c, 10));
        addView(nav, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nav.addView(iconButton(R.drawable.ic_chev2_right, "שנה אחורה", 48, Colors.ON_SURFACE, v -> shiftYear(-1)));
        nav.addView(iconButton(R.drawable.ic_chev_right, "חודש אחורה", 48, Colors.ON_SURFACE, v -> shiftMonth(-1)));
        monthBtn = titleButton();
        yearBtn = titleButton();
        nav.addView(monthBtn, titleParams());
        nav.addView(yearBtn, titleParams());
        nav.addView(iconButton(R.drawable.ic_chev_left, "חודש קדימה", 48, Colors.ON_SURFACE, v -> shiftMonth(1)));
        nav.addView(iconButton(R.drawable.ic_chev2_left, "שנה קדימה", 48, Colors.ON_SURFACE, v -> shiftYear(1)));

        // ---- weekday row + grid
        LinearLayout body = new LinearLayout(c);
        body.setOrientation(VERTICAL);
        body.setPadding(Ui.dpi(c, 3), 0, Ui.dpi(c, 3), Ui.dpi(c, 12));
        addView(body, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout wd = new LinearLayout(c);
        wd.setBackgroundColor(Colors.BAR);
        for (int i = 0; i < 7; i++) {
            TextView t = new TextView(c);
            t.setText(ZmanReminderText.dayLetter(i));
            t.setGravity(Gravity.CENTER);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, Type.BODY);
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            t.setTextColor(i == 5 ? Colors.FRIDAY_HEADER : i == 6 ? Colors.SATURDAY_HEADER : Colors.ON_SURFACE_DIM);
            t.setPadding(0, Ui.dpi(c, 6), 0, Ui.dpi(c, 6));
            t.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // each day cell already says its weekday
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
        swipe = new MonthSwipe(c, this, gridHost, pager());

        // ---- bottom card
        eventRow = new LinearLayout(c);
        card = new SwipeCard(c, eventRow);
        card.setListener((dir, onRow) -> { if (onRow) pageEvent(dir); else pickDay(selected.plusDays(dir)); });
        GradientDrawable cardBg = new GradientDrawable();
        float r = Ui.dp(c, 24);
        cardBg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
        cardBg.setColor(Colors.SURFACE_CONTAINER);
        cardBg.setStroke(Ui.dpi(c, 1), Colors.OUTLINE_VARIANT);
        card.setBackground(cardBg);
        card.setPadding(Ui.dpi(c, 20), Ui.dpi(c, MIN_TOP_DP), Ui.dpi(c, 20), Ui.dpi(c, 22)); // the top has room for the lower part of the portion pill (it grows with the pill, see cardHost)
        card.setClipToPadding(false);
        card.setClipChildren(false); // the next-event row slides up from below its slot
        // The pill sits on the card's top edge, PILL_OVER_DP over the border and the rest in the card's top padding, which follows the pill's height (a large font makes it taller).
        FrameLayout cardHost = new FrameLayout(c) {
            @Override protected void onMeasure(int w, int h) {
                pill.measure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(w), MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED);
                int top = Math.max(Ui.dpi(ctx, MIN_TOP_DP), pill.getMeasuredHeight() - Ui.dpi(ctx, PILL_OVER_DP) + Ui.dpi(ctx, 2));
                if (card.getPaddingTop() != top) card.setPadding(card.getPaddingLeft(), top, card.getPaddingRight(), card.getPaddingBottom());
                int plusTop = Math.max(Ui.dpi(ctx, PLUS_R_DP - PLUS_DP / 2), top - Ui.dpi(ctx, 2) + Ui.dpi(ctx, 3)); // the corner circle; but never up into the portion tab (3 dp clear), which a large font makes taller
                plusP.topMargin = plusTop - top;
                super.onMeasure(w, h);
            }

            @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
                super.onLayout(changed, l, t, r, b);
                pill.offsetTopAndBottom(-Ui.dpi(ctx, PILL_OVER_DP)); // over the card edge, the rest inside it
            }
        };
        cardHost.setClipChildren(false);
        setClipChildren(false); // a child is clipped by its parent's flag: the card (and the pill over its edge) must be allowed past its own bounds
        cardHost.addView(card, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(cardHost, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        pill = new SlideLabel(c, Type.BODY, Colors.PRIMARY_TEXT).regular().wrapping().quick(); // one line: the old text slides out and the new one in, and the pill follows the text's width
        // a tab of the card: its colour, outlined only above the edge, flared into the card's border (the middle of that 1 dp line is 0.5 dp below the edge)
        pill.setBackground(new EdgeBadgeBackground(Colors.SURFACE_CONTAINER, Colors.OUTLINE_VARIANT, Ui.dp(c, 1), Ui.dp(c, PILL_OVER_DP + 0.5f), Ui.dp(c, PILL_FLARE_DP)));
        pill.setPadding(Ui.dpi(c, 14 + PILL_FLARE_DP), Ui.dpi(c, 4), Ui.dpi(c, 14 + PILL_FLARE_DP), Ui.dpi(c, 4)); // the flares take the extra side room
        pill.setVisibility(INVISIBLE); // a week without a portion (a festival) has no pill; it rises in and sinks out
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        pp.leftMargin = pp.rightMargin = Ui.dpi(c, 24); // a long name (three Shabbatot at once) ends in an ellipsis before it reaches the card's rounded corners
        cardHost.addView(pill, pp);

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.TOP);
        card.addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        dateBlock = new LinearLayout(c);
        dateBlock.setOrientation(VERTICAL);
        dateBlock.setClickable(true);
        dateBlock.setBackground(Ui.ripple(c, 0x00000000, 16)); // the whole block opens the times: it answers a press
        dateBlock.setPadding(Ui.dpi(c, 12), 0, Ui.dpi(c, 12), Ui.dpi(c, 5)); // room round the text inside that press highlight; the margins below take it back so the text stays where it was
        dateBlock.setOnClickListener(v -> host().openTimes());
        LinearLayout.LayoutParams dateP = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        dateP.setMarginStart(-Ui.dpi(c, 12));
        // no room above: the portion tab ends 2 dp over the text, and a highlight under it would show as a trimmed shape
        dateP.bottomMargin = -Ui.dpi(c, 5); // it ends 3 dp above the next-event row, the gap between rows of the times list
        dateP.setMarginEnd(Ui.dpi(c, 12)); // and the highlight stops short of the "+"
        row.addView(dateBlock, dateP);

        names = Widgets.text(ctx, Type.BODY, Colors.kindTint(""), Typeface.create("sans-serif-medium", Typeface.BOLD));
        names.setMinLines(ctx.getResources().getConfiguration().fontScale >= 1.5f ? 2 : 1); // the slot never changes height
        heb = Widgets.text(ctx, Type.XLARGE, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        greg = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        dateBlock.addView(names);
        dateBlock.addView(heb);
        dateBlock.addView(greg);

        moment = new MomentLine(c);
        LayoutParams mp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        mp.topMargin = Ui.dpi(c, 4);
        dateBlock.addView(moment.row, mp);

        ImageView plus = new ImageView(c);
        plus.setImageResource(R.drawable.ic_plus);
        plus.setColorFilter(Colors.ON_PRIMARY);
        plus.setScaleType(ImageView.ScaleType.FIT_CENTER);
        plus.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 12)); // a 32 dp plus in the 56 dp button
        plus.setBackground(Ui.ripple(c, Colors.PRIMARY, 18));
        plus.setContentDescription("אירוע חדש");
        plus.setClickable(true);
        Ui.press(plus);
        plus.setOnClickListener(v -> host().openNew());
        plusP = new LinearLayout.LayoutParams(Ui.dpi(c, PLUS_DP), LayoutParams.WRAP_CONTENT);
        plusP.setMarginEnd(Ui.dpi(c, PLUS_R_DP - PLUS_DP / 2 - 20)); // the card pads its content by 20 dp; the circle's centre is PLUS_R_DP from the side (the top margin follows the card's top padding, see cardHost)
        LinearLayout corner = new LinearLayout(c); // the "+" and, free under it, the Omer
        corner.setOrientation(VERTICAL);
        corner.addView(plus, new LinearLayout.LayoutParams(Ui.dpi(c, PLUS_DP), Ui.dpi(c, PLUS_DP)));
        omer = new OmerBadge(c, () -> host().openOmer());
        corner.addView(omer, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        row.addView(corner, plusP);

        // next-event row: slot is always reserved (invisible without events) so the card never changes height
        eventRow.setGravity(Gravity.CENTER_VERTICAL);
        eventRow.setMinimumHeight(Ui.dpi(c, 48));
        eventRow.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 6), Ui.dpi(c, 12), Ui.dpi(c, 6));
        eventRow.setBackground(Ui.ripple(c, Colors.SURFACE_CONTAINER_HIGH, 12));
        eventRow.setClickable(true);
        eventRow.setOnClickListener(v -> host().openEvents());
        View stripe = new View(c);
        stripe.setBackground(Ui.round(c, Colors.PRIMARY, 2));
        eventRow.addView(stripe, new LinearLayout.LayoutParams(Ui.dpi(c, 4), LayoutParams.MATCH_PARENT));
        eventTitle = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        eventTitle.setSingleLine(true);
        eventTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        eventTitle.setPadding(Ui.dpi(c, 10), 0, Ui.dpi(c, 10), 0);
        eventRow.addView(eventTitle, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        eventTime = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        eventTime.setTextDirection(View.TEXT_DIRECTION_LTR);
        eventTime.setFontFeatureSettings("tnum");
        eventRow.addView(eventTime);
        eventMore = Widgets.text(ctx, Type.SMALL, Colors.ON_PRIMARY, Typeface.create("sans-serif-medium", Typeface.BOLD));
        eventMore.setBackground(Ui.round(c, Colors.PRIMARY, 11));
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
    private ImageView iconButton(int res, String description, int widthDp, int tint, OnClickListener l) {
        ImageView v = new ImageView(ctx);
        v.setImageResource(res);
        v.setColorFilter(tint);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8)); // a 32 dp symbol in the 48 dp target: the thin Material strokes stay easy to see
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
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, Type.HEADING);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setTextColor(Colors.ON_SURFACE);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(1);
        t.setAutoSizeTextTypeUniformWithConfiguration(Type.BODY, Type.HEADING, 1, TypedValue.COMPLEX_UNIT_SP); // shrinks to fit the pill (a big font setting never cuts the year)
        t.setBackground(Ui.ripple(ctx, Colors.SURFACE_CONTAINER, 18));
        t.setClickable(true);
        t.setOnClickListener(v -> host().openPicker());
        return t;
    }

    private LinearLayout.LayoutParams titleParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 52), 1);
        p.setMargins(Ui.dpi(ctx, 3), 0, Ui.dpi(ctx, 3), 0);
        return p;
    }

    // ---------- actions ----------
    private void setMode(Mode m) {
        if (m == mode) return;
        mode = m;
        prefs.setGregorian(m == Mode.GREGORIAN);
        readClock(); // after nightfall the two modes mark different days
        anchor = MonthModel.monthStart(mode, selected);
        modeSwitch.select(m == Mode.HEBREW ? 0 : 1, true);
        if (swipe.active()) swipe.end();
        MonthModel model = model();
        CharSequence month = monthBtn.getText(), year = yearBtn.getText();
        chrome(model);
        prefetch();
        // fade-through: the grid and the month and year titles change completely, so fade out, swap data, fade in
        View[] changing = {grid, monthBtn, yearBtn};
        for (View v : changing) v.animate().cancel();
        if (!Motion.enabled(ctx)) { for (View v : changing) v.setAlpha(1); grid.setModel(model, style); return; }
        monthBtn.setText(month); // the titles keep their old text until the fade has taken it away
        yearBtn.setText(year);
        fading = true;
        monthBtn.animate().alpha(0f).setDuration(Motion.GRID_OUT).setInterpolator(Motion.EMPHASIZED_ACCELERATE).start();
        yearBtn.animate().alpha(0f).setDuration(Motion.GRID_OUT).setInterpolator(Motion.EMPHASIZED_ACCELERATE).start();
        grid.animate().alpha(0f).setDuration(Motion.GRID_OUT).setInterpolator(Motion.EMPHASIZED_ACCELERATE).withEndAction(() -> {
            fading = false;
            MonthModel now = model();
            grid.setModel(now, style);
            titles(now);
            for (View v : changing) v.animate().alpha(1f).setDuration(Motion.GRID_IN).setInterpolator(Motion.EMPHASIZED_DECELERATE).start();
        }).start();
    }

    private void titles(MonthModel m) {
        monthBtn.setText(m.monthTitle);
        yearBtn.setText(m.yearTitle);
    }

    /** Jump to a day chosen elsewhere (date picker). */
    public void goTo(LocalDate d) { pickDay(d); }

    private int moves;

    /** How many times the chosen day has changed, by a tap, a swipe or a month's turn. */
    public int moves() { return moves; }

    private void select(LocalDate d) {
        if (!d.equals(selected)) moves++;
        selected = d;
    }

    private void pickDay(LocalDate d) {
        cardDir = d.isAfter(selected) ? 1 : d.isBefore(selected) ? -1 : 0;
        select(d);
        LocalDate a = MonthModel.monthStart(mode, d);
        int dir = a.equals(anchor) ? 0 : a.isAfter(anchor) ? 1 : -1;
        anchor = a;
        userTap = true;
        try { render(dir); } finally { userTap = false; cardDir = 0; }
    }

    private void shiftMonth(int dir) { land(MonthModel.shiftMonth(mode, anchor, dir), dir); }

    // Sideways swipe between months lives in MonthSwipe; this is what it needs from the screen.
    private MonthSwipe.Pager pager() {
        return new MonthSwipe.Pager() {
            @Override public MonthGrid grid() { return grid; }

            @Override public MonthGrid peek() { return peek; }

            @Override public void fillPeek(int dir) {
                peekModel = withEventDots(neighbour(dir));
                peek.setModel(peekModel, style);
            }

            @Override public void rebuildGrid() { if (fading) { fading = false; MonthModel now = model(); grid.setModel(now, style); titles(now); } } // only a cancelled mode-switch fade leaves the old month there

            @Override public void commit(int dir) {
                LocalDate a = MonthModel.shiftMonth(mode, anchor, dir);
                select(MonthModel.landOn(mode, a, selected));
                anchor = a;
                MonthGrid t = grid; grid = peek; peek = t;
                grid.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
                peek.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                chrome(peekModel != null ? peekModel : model()); // the grid that just arrived is the month to show
                peekModel = null;
                prefetch();
            }
        };
    }

    /** The month next to the shown one ({@code dir} +1 next, -1 previous): the one built ahead if it is still the right one, else built now. */
    private MonthModel neighbour(int dir) {
        Ahead a = ahead[dir > 0 ? 1 : 0];
        if (a != null && a.mode == mode && a.anchor.equals(anchor) && a.selected.equals(selected) && a.today.equals(today)) {
            try { return a.model.get(); } catch (Exception e) { /* build it here below */ }
        }
        return build(mode, MonthModel.shiftMonth(mode, anchor, dir), selected, today);
    }

    private static MonthModel build(Mode mode, LocalDate month, LocalDate selected, LocalDate today) {
        return MonthModel.build(mode, month, MonthModel.landOn(mode, month, selected), today);
    }

    /** Start building both neighbour months in the background; called whenever the shown month or day changes. */
    private void prefetch() {
        for (int i = 0; i < 2; i++) {
            if (ahead[i] != null) ahead[i].model.cancel(false);
            final Mode m = mode; final LocalDate an = anchor, sel = selected, td = today, month = MonthModel.shiftMonth(mode, anchor, i == 0 ? -1 : 1);
            ahead[i] = new Ahead(m, an, sel, td, BUILDER.submit(() -> build(m, month, sel, td)));
        }
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) { return swipe.intercept(e); }

    @Override public boolean onTouchEvent(MotionEvent e) { return swipe.touch(e) || super.onTouchEvent(e); }

    private void shiftYear(int dir) { land(MonthModel.shiftYear(mode, anchor, dir), 0); } // year jumps only crossfade

    private void land(LocalDate newAnchor, int dir) {
        select(MonthModel.landOn(mode, newAnchor, selected));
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
        readClock();
        render(0);
    }

    /**
     * Which day the grid marks: in Hebrew mode the new Hebrew day from nightfall on, in Gregorian mode the clock's date until midnight. A
     * selection that was on the marked day follows it.
     */
    private void readClock() {
        long now = Today.millis();
        civil = Today.date();
        long stars = RestTimes.nightfall(civil, place);
        night = now >= stars;
        LocalDate marked = night && mode == Mode.HEBREW ? civil.plusDays(1) : civil;
        if (!marked.equals(today)) {
            boolean wasToday = selected.equals(today);
            today = marked;
            if (wasToday) { selected = today; anchor = MonthModel.monthStart(mode, today); }
        }
        removeCallbacks(turn);
        long midnight = civil.plusDays(1).atStartOfDay(Today.zone()).toInstant().toEpochMilli();
        postDelayed(turn, Math.max(1000, (night ? midnight : Math.min(stars, midnight)) - now + 500));
    }

    /** The card is about tonight: the marked day is selected and the stars are out. */
    private boolean tonight() { return night && selected.equals(today); }

    /** The day whose Hebrew date, holiday, Omer count and portion the card shows. */
    public LocalDate hebrewDate() { return tonight() ? civil.plusDays(1) : selected; }

    /** The day of the card's clock things: times of day, candle lighting, events, "+". */
    public LocalDate civilDate() { return tonight() ? civil : selected; }

    public LocalDate markedToday() { return today; }

    /** The day of the event the row shows, else {@link #civilDate}. */
    public LocalDate eventDay() { return rowDay != null ? rowDay : civilDate(); } // as drawn: a tap opens what the row says

    private int tonightEvents; // how many of the row's events are still tonight's, ahead of the marked day's own

    /** What the row pages through. When the marked day is tomorrow by the clock, what is still to come tonight leads, then its own events. */
    private java.util.List<com.galaxyjewishcalendar.revived.events.Event> cardEvents() {
        tonightEvents = 0;
        if (host == null) return java.util.Collections.emptyList();
        LocalDate clockDay = civilDate();
        if (clockDay.equals(selected)) return host.eventsOn(selected);
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> out = new java.util.ArrayList<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (com.galaxyjewishcalendar.revived.events.Event x : host.eventsOn(clockDay)) if (notOver(x, clockDay) && seen.add(x.id)) out.add(x);
        tonightEvents = out.size();
        for (com.galaxyjewishcalendar.revived.events.Event x : host.eventsOn(selected)) if (seen.add(x.id)) out.add(x);
        return out;
    }

    /** Whether the event has not ended yet at this time of {@code day}. */
    private static boolean notOver(com.galaxyjewishcalendar.revived.events.Event x, LocalDate day) {
        java.time.LocalTime now = Today.time();
        // a repeat carries the dates of its first time: it runs past midnight when those two differ
        return x.end.isAfter(x.repeat == com.galaxyjewishcalendar.revived.events.Event.Repeat.ONCE ? day : x.start) || x.endMin >= now.getHour() * 60 + now.getMinute();
    }

    public int tier() { return Tier.forFont(lastTier < 0 ? Tier.A : lastTier, ctx.getResources().getConfiguration().fontScale); }

    public Mode mode() { return mode; }

    public LocalDate selectedDate() { return selected; }

    public boolean isSelectedToday() { return selected.equals(today); }

    public GeoLocation place() { return place; }

    public void setPlace(GeoLocation g) { place = g; refreshToday(); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { render(0); }

    /** Show the current state. {@code dir}: +1 next month, -1 previous, 0 no month slide. */
    public void render(int dir) {
        if (swipe.active()) swipe.end();
        MonthModel m = model();
        grid.setModel(m, style);
        chrome(m);
        if (dir != 0) slideIn(dir);
        prefetch();
    }

    /** Model of the current month; also refreshes the cell style (it depends on the screen height). */
    private MonthModel model() {
        float areaDp = getHeight() / ctx.getResources().getDisplayMetrics().density;
        float cell6 = areaDp > 0 ? Tier.cellHeightDp(areaDp) : 80f;
        int tier = Tier.of(cell6, lastTier);
        lastTier = tier;
        style = new CellStyle(Tier.forFont(tier, ctx.getResources().getConfiguration().fontScale), prefs.showOtherDate(), prefs.holidayStyle(), Tier.nudgeDp(cell6));
        return withEventDots(MonthModel.build(mode, anchor, selected, today));
    }

    /** Marks the days that have at least one event (the small corner dot; a ring when every event of the day is silenced on Shabbat or a holiday). */
    private MonthModel withEventDots(MonthModel m) {
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> all = host == null ? java.util.Collections.emptyList() : host.allEvents();
        if (all.isEmpty()) return m;
        GeoLocation where = place;
        java.time.ZoneId zone = Today.zone();
        for (MonthModel.Cell c : m.cells) {
            boolean rings = false;
            for (com.galaxyjewishcalendar.revived.events.Event e : all) {
                if (!e.occursOn(c.date)) continue;
                c.hasEvents = true;
                if (!e.silentOn(c.date, zone, RestTimes.in(where))) { rings = true; break; }
            }
            c.silent = c.hasEvents && !rings;
        }
        return m;
    }

    /** The portion pill: a week with a portion lets it rise in and one without lets it sink into the card; between two portions the text slides the way the day moved and the pill grows or shrinks to it. */
    private void setPill(String portion, int dir) {
        if (portion == null) { showPill(false); return; }
        pill.set("שבוע פרשת " + portion, pillWanted == 1 ? dir : 0); // already there: the text slides the way the day moved; just coming: no slide
        showPill(true);
    }

    /** The pill rises out of the card edge into its place, and sinks back into it when the week has no portion. */
    private void showPill(boolean show) {
        int w = show ? 1 : 0;
        if (w == pillWanted) return;
        boolean first = pillWanted < 0;
        pillWanted = w;
        pill.tuck(show, !first);
    }

    /** One labelled time of the day's start or end, "כניסת שבת 16:42"; a fast day has two halves, "כניסת הצום 5:08" and "צאת הצום 19:01". */
    private final class MomentLine {
        final LinearLayout row;
        private final TextView label, time, dot;

        MomentLine(Context c) {
            row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dpi(c, 32)); // reserved even on days without a line, so nothing jumps
            label = Widgets.text(ctx, Type.TITLE, Colors.PRIMARY_TEXT, Typeface.create("sans-serif-medium", Typeface.BOLD));
            time = Widgets.text(ctx, Type.TITLE, Colors.PRIMARY_TEXT, Typeface.create("sans-serif-medium", Typeface.BOLD));
            dot = Widgets.text(ctx, Type.TITLE, Colors.PRIMARY_TEXT, Typeface.create("sans-serif-medium", Typeface.BOLD)); // the two halves of a fast day are told apart by a dot
            dot.setText("·");
            dot.setPadding(Ui.dpi(c, 3), 0, Ui.dpi(c, 3), 0);
            dot.setVisibility(GONE);
            row.addView(label);
            row.addView(dot);
            row.addView(time);
            row.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> levelBaselines());
        }

        /** The words (Hebrew, from another font) and the time sit centred in their own boxes, which puts their baselines a few dp apart: the time moves to the words' baseline. */
        private void levelBaselines() {
            if (label.getBaseline() < 0 || time.getBaseline() < 0) return;
            for (TextView v : new TextView[] {time, dot}) {
                float d = (label.getTop() + label.getBaseline()) - (v.getTop() + v.getBaseline());
                if (v.getTranslationY() != d) v.setTranslationY(d);
            }
            centreDot();
        }

        /** The texts of the two halves are not equally long, so the dot would sit nearer one: it moves to the middle of the gap between them (both texts start at the right edge of their half). */
        private void centreDot() {
            if (dot.getVisibility() != VISIBLE || label.getLayout() == null) return;
            float gapStart = time.getRight(), gapEnd = label.getRight() - label.getLayout().getLineWidth(0);
            float d = (gapStart + gapEnd) / 2f - (dot.getLeft() + dot.getRight()) / 2f;
            if (dot.getTranslationX() != d) dot.setTranslationX(d);
        }

        /** One moment: the words, then the bold time. */
        void set(CharSequence l, CharSequence t) {
            show(l, t, false);
        }

        /** Both moments of a fast day: two equal halves, each on one line that shrinks to fit, so the card keeps its height. */
        void setHalves(CharSequence first, CharSequence second) {
            show(first, second, true);
        }

        private void show(CharSequence l, CharSequence t, boolean halves) {
            for (TextView v : new TextView[] {label, time}) {
                v.setLayoutParams(new LinearLayout.LayoutParams(halves ? 0 : LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, halves ? 1 : 0));
                if (halves) v.setAutoSizeTextTypeUniformWithConfiguration(row.getResources().getConfiguration().fontScale >= 1.5f ? 10 : 11, Type.TITLE, 1, TypedValue.COMPLEX_UNIT_SP);
                else { v.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE); v.setTextSize(TypedValue.COMPLEX_UNIT_SP, Type.TITLE); }
                v.setMaxLines(halves ? 1 : Integer.MAX_VALUE); // a half never takes a second line: the text shrinks instead
            }
            time.setTextDirection(halves ? View.TEXT_DIRECTION_INHERIT : View.TEXT_DIRECTION_LTR); // a bare time is read left to right; a half is words then time
            time.setPadding(0, 0, halves ? 0 : Ui.dpi(row.getContext(), 6), 0); // right = start (the screen is always right to left; setPaddingRelative came out mirrored)
            dot.setVisibility(halves ? VISIBLE : GONE);
            label.setText(l);
            time.setText(t);
            for (View v : new View[] {label, time, row}) v.forceLayout(); // measured again with the new text, even if an ancestor still thinks it is waiting for a layout
            if (halves) row.post(this::level);
        }

        /** The two halves shrink on their own; the longer one decides, so both read at one size. */
        private void level() {
            float px = Math.min(label.getTextSize(), time.getTextSize());
            dot.setTextSize(TypedValue.COMPLEX_UNIT_PX, px); // the dot reads at the size of the halves
            if (time.getVisibility() != VISIBLE || label.getTextSize() == time.getTextSize()) return;
            for (TextView v : new TextView[] {label, time}) { v.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, px); }
        }
    }

    /** The evening by the clock's day: "יום ראשון בלילה", and the two that have names of their own. */
    private static String nightName(LocalDate day) {
        switch (day.getDayOfWeek()) {
            case FRIDAY: return "ליל שבת";
            case SATURDAY: return "מוצאי שבת";
            default: return MonthModel.dayName(day) + " בלילה";
        }
    }

    /** High contrast: the grid's gap colour runs on behind the bottom card, one sheet with no cut (owner). */
    @Override protected void onDraw(android.graphics.Canvas canvas) {
        if (Colors.GRID_GAP == 0) return;
        android.graphics.Paint p = new android.graphics.Paint();
        p.setColor(Colors.GRID_GAP);
        canvas.drawRect(0, ((View) gridHost.getParent()).getTop() + gridHost.getTop(), getWidth(), getHeight(), p);
    }

    /** Everything except the grid: titles, mode switch, today pill, bottom card. */
    private void chrome(MonthModel m) {
        titles(m);
        syncToday(!isTodayShown());

        // bottom card; a tapped day cross-slides from the old text (a picture taken now) to the new
        android.graphics.Bitmap before = userTap && shownDay != null && !shownDay.equals(selected) ? Motion.snapshot(dateBlock) : null;
        LocalDate hebrew = hebrewDate(), clockDay = civilDate();
        HolidayInfo info = HolidayInfo.of(hebrew.getYear(), hebrew.getMonthValue(), hebrew.getDayOfMonth());
        names.setText(info.names.isEmpty() ? " " : String.join(" · ", info.names));
        names.setTextColor(Colors.kindTint(info.kind));
        heb.setText(MonthModel.hebrewFull(hebrew));
        String dayName = tonight() ? nightName(clockDay) : MonthModel.dayName(clockDay);
        greg.setText(dayName + " · " + MonthModel.gregorianFull(clockDay));
        omer.set(Omer.day(hebrew), shownDay != null && !shownDay.equals(selected)); // not on the first draw or a redraw of the same day
        setPill(WeekPortion.of(hebrew), cardDir != 0 ? cardDir : shownDay == null ? 0 : Integer.signum(selected.compareTo(shownDay))); // a month step moves the selection too, so the text slides that way as well
        shownDay = selected;
        java.util.List<ShabbatLine.Moment> moments = new java.util.ArrayList<>();
        java.util.List<String> times = new java.util.ArrayList<>();
        for (ShabbatLine.Moment mo : ShabbatLine.day(clockDay.getYear(), clockDay.getMonthValue(), clockDay.getDayOfMonth())) {
            String t = MomentTimes.time(mo, clockDay, place, prefs.candleMinutes());
            if (!t.isEmpty()) { moments.add(mo); times.add(t); }
        }
        boolean hasLine = !moments.isEmpty();
        moment.row.setVisibility(hasLine ? VISIBLE : INVISIBLE);
        if (moments.size() > 1) { // a fast day: its end has the stars, small, so the two halves still fit
            java.util.List<String> halves = MomentTimes.parts(moments, clockDay, place, prefs.candleMinutes());
            int pic = ctx.getResources().getConfiguration().fontScale >= 1.5f ? 14 : 16; // smaller pictures beside bigger words, or the half would have no room for its time
            moment.setHalves(MomentIcon.lead(ctx, moments.get(0), clockDay, MomentIcon.trail(ctx, moments.get(0), halves.get(0), Colors.PRIMARY_TEXT, pic, false), Colors.PRIMARY_TEXT, pic), MomentIcon.trail(ctx, moments.get(1), halves.get(1), Colors.PRIMARY_TEXT, pic, false));
        } else if (hasLine) {
            moment.set(MomentIcon.lead(ctx, moments.get(0), clockDay, moments.get(0).label, Colors.PRIMARY_TEXT, 24), MomentIcon.trail(ctx, moments.get(0), times.get(0), Colors.PRIMARY_TEXT, 24, true));
        } else moment.set("", "");
        dateBlock.requestLayout();
        StringBuilder said = new StringBuilder();
        for (int i = 0; i < moments.size(); i++) said.append(moments.get(i).label).append(" בשעה ").append(times.get(i)).append(". ");
        dateBlock.setContentDescription(dayName + ", " + MonthModel.hebrewFull(hebrew) + ". " + said + "פתיחת זמני היום");

        if (before != null && cardDir != 0) Motion.crossSlide(dateBlock, before, cardDir);

        renderNextEvent();
    }

    private LocalDate evDay, evClockDay; // the days evIdx belongs to
    private LocalDate rowDay; // the day of the event the row shows; null with no event
    private int evIdx;        // which event of the day the row shows

    /** The row shows one event of the day: today the first that has not ended yet (else the last), other days the first; swiping the row pages through them. */
    private void renderNextEvent() {
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> evs = cardEvents();
        boolean animate = userTap && Motion.enabled(ctx);
        // the row stays on screen but shows another event (other day, or paged): its content cross-slides, the row itself stays put
        android.graphics.Bitmap before = cardDir != 0 && !evs.isEmpty() && rowTarget && eventRow.getVisibility() == VISIBLE ? rowContent() : null;
        if (evs.isEmpty()) { rowDay = null; card.setPaging(false); setEventRow(false, animate); eventRow.setClickable(false); return; }
        if (!selected.equals(evDay) || !civilDate().equals(evClockDay)) {
            evDay = selected;
            evClockDay = civilDate();
            evIdx = 0;
            if (selected.equals(today) && civilDate().equals(selected)) { // (after nightfall the list already starts at what is next)
                evIdx = evs.size() - 1;
                for (int i = 0; i < evs.size(); i++) if (notOver(evs.get(i), selected)) { evIdx = i; break; }
            }
        }
        evIdx = Math.min(evIdx, evs.size() - 1);
        com.galaxyjewishcalendar.revived.events.Event e = evs.get(evIdx);
        rowDay = !civilDate().equals(selected) && evIdx >= tonightEvents ? selected : civilDate();
        String title = e.title.isEmpty() ? "ללא כותרת" : e.title;
        String time = (!civilDate().equals(selected) && evIdx >= tonightEvents ? "מחר " : "") + com.galaxyjewishcalendar.revived.events.Event.hhmm(e.startMin);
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
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> evs = cardEvents();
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
            eventRow.animate().alpha(1f).translationX(0f).setDuration(Motion.ROW_IN).setInterpolator(Motion.STANDARD).start();
        } else {
            eventRow.animate().alpha(0f).translationX(cardDir * shift).setDuration(Motion.ROW_OUT).setInterpolator(Motion.STANDARD)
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

    private void ghostRow(android.graphics.Bitmap before) { Motion.crossSlide(eventRow, before, cardDir); }

    /** The "היום" pill exists only when it can act: fades and grows in when today is not shown, and shrinks out when it is. */
    private void syncToday(boolean want) {
        int w = want ? 1 : 0;
        if (w == todayWanted) return;
        boolean first = todayWanted < 0;
        todayWanted = w;
        Motion.pop(todayBtn, want, !first);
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
        grid.animate().translationX(0).alpha(1f).setDuration(Motion.MONTH).setInterpolator(Motion.DECELERATE).start();
    }
}
