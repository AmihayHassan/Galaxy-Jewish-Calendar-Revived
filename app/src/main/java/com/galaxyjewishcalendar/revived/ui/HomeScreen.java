package com.galaxyjewishcalendar.revived.ui;

import android.animation.TimeInterpolator;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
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
    private final TextView[] weekdays = new TextView[7];
    private final MonthGrid grid;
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
        LinearLayout sw = new LinearLayout(c);
        sw.setBackground(Ui.round(c, Colors.BG, 18));
        sw.setPadding(Ui.dpi(c, 3), Ui.dpi(c, 3), Ui.dpi(c, 3), Ui.dpi(c, 3));
        modeHeb = modePill("עברי", Mode.HEBREW);
        modeGreg = modePill("לועזי", Mode.GREGORIAN);
        sw.addView(modeHeb);
        sw.addView(modeGreg);
        start.addView(sw);

        todayBtn = new TextView(c);
        todayBtn.setText("היום");
        todayBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        todayBtn.setTypeface(Typeface.DEFAULT_BOLD);
        todayBtn.setGravity(Gravity.CENTER);
        todayBtn.setMinHeight(Ui.dpi(c, 36));
        todayBtn.setPadding(Ui.dpi(c, 13), 0, Ui.dpi(c, 13), 0);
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

        grid = new MonthGrid(c);
        grid.setOnDay(this::pickDay);
        LayoutParams gp = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1);
        gp.topMargin = Ui.dpi(c, 3);
        body.addView(grid, gp);

        // ---- bottom card
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        float r = Ui.dp(c, 24);
        cardBg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
        cardBg.setColor(Colors.CARD);
        cardBg.setStroke(Ui.dpi(c, 1), Colors.DIVIDER);
        card.setBackground(cardBg);
        card.setPadding(Ui.dpi(c, 20), Ui.dpi(c, 16), Ui.dpi(c, 20), Ui.dpi(c, 22));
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
        plus.setOnClickListener(v -> host().openNew());
        row.addView(plus, new LinearLayout.LayoutParams(Ui.dpi(c, 56), Ui.dpi(c, 56)));

        // next-event row: slot is always reserved (invisible without events) so the card never changes height
        eventRow = new LinearLayout(c);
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
        render(0);
    }

    /** Jump to a day chosen elsewhere (date picker). */
    public void goTo(LocalDate d) { pickDay(d); }

    private void pickDay(LocalDate d) {
        selected = d;
        LocalDate a = MonthModel.monthStart(mode, d);
        int dir = a.equals(anchor) ? 0 : a.isAfter(anchor) ? 1 : -1;
        anchor = a;
        render(dir);
    }

    private void shiftMonth(int dir) { land(MonthModel.shiftMonth(mode, anchor, dir), dir); }

    // Sideways swipe changes the month. The screen is right to left, so a finger moving right is "forward" (like turning a Hebrew book).
    private float downX, downY;
    private boolean swiping;

    @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e) {
        switch (e.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN: downX = e.getRawX(); downY = e.getRawY(); swiping = false; break;
            case android.view.MotionEvent.ACTION_MOVE: {
                float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                int slop = android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop();
                if (Math.abs(dx) > 2 * slop && Math.abs(dx) > 2 * Math.abs(dy)) { swiping = true; return true; }
                break;
            }
            default: break;
        }
        return false;
    }

    @Override public boolean onTouchEvent(android.view.MotionEvent e) {
        if (!swiping) return super.onTouchEvent(e);
        int a = e.getActionMasked();
        if (a == android.view.MotionEvent.ACTION_UP) {
            float dx = e.getRawX() - downX;
            if (Math.abs(dx) > Ui.dpi(getContext(), 60)) shiftMonth(dx > 0 ? 1 : -1);
            swiping = false;
        } else if (a == android.view.MotionEvent.ACTION_CANCEL) swiping = false;
        return true;
    }

    private void shiftYear(int dir) { land(MonthModel.shiftYear(mode, anchor, dir), 0); } // year jumps only crossfade

    private void land(LocalDate newAnchor, int dir) {
        selected = MonthModel.landOn(mode, newAnchor, selected);
        anchor = newAnchor;
        render(dir);
    }

    private void goToday() {
        if (isTodayShown()) return;
        int dir = MonthModel.monthStart(mode, today).isAfter(anchor) ? 1 : -1;
        selected = today;
        anchor = MonthModel.monthStart(mode, today);
        render(dir);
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

    // ---------- drawing the state ----------
    /** Show the current state. {@code dir}: +1 next month, -1 previous, 0 no month slide. */
    public void render(int dir) {
        MonthModel m = MonthModel.build(mode, anchor, selected, today);

        float areaDp = getHeight() / ctx.getResources().getDisplayMetrics().density;
        float cell6 = areaDp > 0 ? Tier.cellHeightDp(areaDp) : 80f;
        int tier = Tier.of(cell6, lastTier);
        lastTier = tier;
        grid.setModel(m, new CellStyle(tier, prefs.showOtherDate(), prefs.holidayStyle(), Tier.nudgeDp(cell6)));

        monthBtn.setText(m.monthTitle);
        yearBtn.setText(m.yearTitle);
        stylePill(modeHeb, mode == Mode.HEBREW);
        stylePill(modeGreg, mode == Mode.GREGORIAN);
        boolean todayShown = isTodayShown();
        todayBtn.setEnabled(!todayShown);
        todayBtn.setContentDescription(todayShown ? "היום, כבר מסומן" : "חזרה להיום");
        todayBtn.setTextColor(todayShown ? Colors.DISABLED_TEXT : Colors.ON_ACCENT);
        GradientDrawable tb = Ui.round(ctx, todayShown ? 0x00000000 : Colors.ACCENT, 18);
        tb.setStroke(Ui.dpi(ctx, 2), todayShown ? Colors.DISABLED_EDGE : Colors.ACCENT);
        todayBtn.setBackground(tb);

        // bottom card
        HolidayInfo info = HolidayInfo.of(selected.getYear(), selected.getMonthValue(), selected.getDayOfMonth());
        names.setText(info.names.isEmpty() ? " " : String.join(" · ", info.names));
        names.setTextColor(Colors.kindTint(info.kind));
        heb.setText(MonthModel.hebrewFull(selected));
        greg.setText(MonthModel.dayName(selected) + " · " + MonthModel.gregorianFull(selected));
        ShabbatLine.Moment mo = ShabbatLine.of(selected.getYear(), selected.getMonthValue(), selected.getDayOfMonth());
        String time = mo == null ? "" : MomentTimes.time(mo, selected, place, prefs.candleMinutes());
        boolean hasLine = mo != null && !time.isEmpty();
        momentRow.setVisibility(hasLine ? VISIBLE : INVISIBLE);
        momentLabel.setText(hasLine ? mo.label : "");
        momentTime.setText(time);
        dateBlock.setContentDescription(MonthModel.dayName(selected) + ", " + MonthModel.hebrewFull(selected) + ". "
                + (hasLine ? mo.label + " בשעה " + time + ". " : "") + "פתיחת זמני היום");

        renderNextEvent();
        if (dir != 0) slideIn(dir);
    }

    /** Today: the first event that has not ended yet (else the last one); other days: the first. "+N" counts the rest. */
    private void renderNextEvent() {
        java.util.List<com.galaxyjewishcalendar.revived.events.Event> evs = host == null ? java.util.Collections.emptyList() : host.eventsOn(selected);
        if (evs.isEmpty()) { eventRow.setVisibility(INVISIBLE); eventRow.setClickable(false); return; }
        int next = 0;
        if (selected.equals(today)) {
            java.time.LocalTime now = java.time.LocalTime.now();
            int nowMin = now.getHour() * 60 + now.getMinute();
            next = evs.size() - 1;
            for (int i = 0; i < evs.size(); i++) {
                com.galaxyjewishcalendar.revived.events.Event e = evs.get(i);
                if ((e.repeat == com.galaxyjewishcalendar.revived.events.Event.Repeat.ONCE && e.end.isAfter(selected)) || e.endMin >= nowMin) { next = i; break; }
            }
        }
        com.galaxyjewishcalendar.revived.events.Event e = evs.get(next);
        String title = e.title.isEmpty() ? "ללא כותרת" : e.title;
        eventRow.setVisibility(VISIBLE);
        eventRow.setClickable(true);
        eventTitle.setText(title);
        eventTime.setText(com.galaxyjewishcalendar.revived.events.Event.hhmm(e.startMin));
        eventMore.setVisibility(evs.size() > 1 ? VISIBLE : GONE);
        eventMore.setText("+" + (evs.size() - 1));
        eventRow.setContentDescription("האירוע הבא: " + title + ", " + com.galaxyjewishcalendar.revived.events.Event.hhmm(e.startMin)
                + (evs.size() > 1 ? ". ועוד " + (evs.size() - 1) + " אירועים" : "") + ". לחיצה לפתיחת כל האירועים");
    }

    private void stylePill(TextView t, boolean on) {
        t.setBackground(on ? Ui.round(ctx, Colors.SELECTED, 15) : null);
        t.setTextColor(on ? Colors.WHITE : Colors.GRAY);
        t.setTypeface(Typeface.create("sans-serif-medium", on ? Typeface.BOLD : Typeface.NORMAL));
        t.setSelected(on);
    }

    /** Month change: new month bound first, then a short slide + fade; fast repeated taps skip the animation. */
    private void slideIn(int dir) {
        long now = SystemClock.uptimeMillis();
        boolean quick = now - lastNav < 250;
        lastNav = now;
        grid.animate().cancel();
        if (!Motion.enabled(ctx) || quick) { grid.setTranslationX(0); grid.setAlpha(1); return; }
        TimeInterpolator out = new DecelerateInterpolator();
        grid.setTranslationX(-dir * grid.getWidth() * Motion.SHIFT_MONTH); // RTL: next month comes in from the left
        grid.setAlpha(0f);
        grid.animate().translationX(0).alpha(1f).setDuration(Motion.MONTH).setInterpolator(out).start();
    }
}
