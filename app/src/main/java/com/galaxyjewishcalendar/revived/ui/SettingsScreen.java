package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import com.galaxyjewishcalendar.revived.zmanim.MomentTimes;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Settings: a list of categories and one screen for each (display, Shabbat, updates; learning and reminders open their own pages).
 * Changes apply at once. Options that cannot work on a small screen are hidden with a short caption in their place (the saved
 * choice is never overwritten).
 */
public final class SettingsScreen extends LinearLayout {
    private final Context ctx;
    private final Prefs prefs;
    private final LinearLayout column;
    private final ScrollView scroll;
    private final TopBar bar;
    private final Host host;
    static final String[] THEMES = {"כהה", "בהיר", "אוטומטי"}; // in the order of Colors.DARK, LIGHT, SYSTEM (LookSettingsTest checks it)
    private static final String[] PALETTES = {"קלאסי", "מודרני", "מגן עיניי"}; // in the order of Colors.CLASSIC, MODERN, MAGEN
    private static final int[] PALETTE_ORDER = {Colors.MODERN, Colors.CLASSIC, Colors.MAGEN}; // the order in the picker
    private static final String[] PALETTE_HELP = {"הצבעים המקוריים", "צבעי פסטל רכים", "טורקיז וזהב"};
    private static final String[] THEME_HELP = {"תמיד כהה, נוח לעיניים בחושך", "תמיד בהיר", "לפי המערכת של הטלפון"}; // by the same numbers
    private static final int[] THEME_ORDER = {Colors.SYSTEM, Colors.LIGHT, Colors.DARK}; // the order in the picker

    /** What Settings needs from the app around it. */
    public interface Host {
        /** Leave Settings (back from the list). */
        void close();
        /** A calendar option changed: the calendar is drawn again. */
        void changed();
        /** The theme or the contrast changed: every colour is read again, so the screen is built anew. */
        void lookChanged();
        /** The sheet the theme choice opens in. */
        Sheet sheet();
        void openCycles();
        void openReminders();
        void exportEvents();
        void importEvents();
        void checkUpdate();
        /** The second line of the update row (read each time the screen is built). */
        String updateStatus();
        /** A newer version was found (the hub row then says so; otherwise it describes the page). */
        boolean updateWaiting();
    }

    /** The screens of Settings: the list of categories, then one screen for each. */
    public enum Page {
        HUB("הגדרות"), DISPLAY("תצוגה"), SHABBAT("שבת וחג"), EVENTS("גיבוי ושחזור אירועים"), UPDATES("עדכונים");
        final String title;
        Page(String title) { this.title = title; }

        /** The page with this name, or null (nothing saved, or a name an older version saved that no longer exists). */
        public static Page named(String name) {
            for (Page p : values()) if (p.name().equals(name)) return p;
            return null;
        }
    }
    private Page page = Page.HUB;
    private int tier = Tier.A;
    private MonthModel.Mode mode = MonthModel.Mode.HEBREW;
    private GeoLocation place;
    private LocalDate selected = Today.date();
    private LocalDate previewDay = selected; // the day marked as selected in the preview (it only lives in the preview)
    // what each switch and option showed before the last rebuild: a rebuilt control starts from that and eases to its new state
    private final java.util.Map<String, Boolean> shown = new java.util.HashMap<>();
    private FrameLayout previewStrip; // the pager that holds the preview week and the weeks beside it
    private CellView[] previewViews, previewLater, previewEarlier; // this week's cells, and those of the weeks beside it
    private FillChip previewToday; // the "היום" pill: a ring while today is selected, filled and working when another day is
    private CellStyle previewStyle;
    private boolean previewTwoLines;

    public SettingsScreen(Context c, Prefs prefs, Host host) {
        super(c);
        ctx = c;
        this.prefs = prefs;
        this.host = host;
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.SURFACE);

        bar = new TopBar(c, R.drawable.ic_back, "חזרה", () -> { if (!back()) host.close(); }, true);
        addView(bar, TopBar.size(c));

        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        column = new LinearLayout(c);
        column.setOrientation(VERTICAL);
        column.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 32));
        scroll.addView(column, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
    }

    public Page page() { return page; }

    public int scrollY() { return scroll.getScrollY(); }

    /** Back to a place in the list (after the screen was rebuilt), once its content has been laid out. */
    public void restoreScroll(int y) {
        scroll.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                if (column.getHeight() == 0) return true; // not laid out yet: the next frame
                scroll.getViewTreeObserver().removeOnPreDrawListener(this);
                scroll.scrollTo(0, y);
                return true;
            }
        });
    }

    /** Back inside Settings: from a category screen to the list. False on the list itself (the caller leaves Settings). */
    public boolean back() {
        if (page == Page.HUB) return false;
        go(Page.HUB);
        return true;
    }

    private void go(Page next) {
        int dir = next == Page.HUB ? -1 : 1;
        android.graphics.Bitmap before = Motion.snapshot(scroll);
        page = next;
        shown.clear();
        build();
        scroll.scrollTo(0, 0);
        Motion.crossSlide(scroll, before, dir);
    }

    /** Draw again (something shown here changed elsewhere, like the reminders summary). */
    public void rebuild() { build(); }

    /** Rebuild for the current screen tier and calendar mode (the other-date switch names the other calendar). */
    public void show(int tier, MonthModel.Mode mode, GeoLocation place, LocalDate selected) { show(tier, mode, place, selected, Page.HUB); }

    /** As above, opening on {@code page} (the screen was recreated for a new theme). */
    public void show(int tier, MonthModel.Mode mode, GeoLocation place, LocalDate selected, Page page) {
        this.page = page;
        this.selected = selected;
        this.tier = tier;
        this.mode = mode;
        this.place = place;
        this.previewDay = previewOpensOn(selected);
        shown.clear(); // opening the screen never animates
        build();
    }

    private LinearLayout candleRow; // kept across builds so the changed digits can slide
    private TextView candlePrefix;
    private Clock candleClock;
    private int shownCandleTime; // minutes after midnight

    private void changed() {
        android.graphics.Bitmap old = previewStrip == null ? null : Motion.snapshot(previewStrip); // the preview cross-fades to its new look
        host.changed();
        build();
        // The old picture fades out over the new, fully drawn week: what did not change is the same colour under and over it, so it
        // stays steady; only what changed fades (fading the new week in as well made everything dip halfway).
        if (old != null) Motion.ghost(previewStrip, old, 0, Motion.PREVIEW, true, null);
    }

    /**
     * Show another day as selected. Within the same week the cells stay and only the selection eases, as it does in the calendar grid;
     * another week is drawn again and fades in over the old one.
     */
    private void movePreview(LocalDate d) {
        if (d.equals(previewDay)) return;
        boolean sameWeek = false;
        for (CellView v : previewViews) if (v.cell().date.equals(d)) sameWeek = true;
        if (!sameWeek) { // a week far away: one page slides toward it, the way a swipe would, and it is shown at once
            todayPillState(d, true);
            ((WeekPager) previewStrip).slideTo(d, d.isAfter(previewDay) ? 1 : -1);
            return;
        }
        previewDay = d;
        List<MonthModel.Cell> week = previewWeek(previewDay);
        for (int c = 0; c < 7; c++) previewViews[c].bind(week.get(c), previewStyle, previewTwoLines);
        todayPillState(previewDay, true);
    }

    /** The pill fills in (and can be pressed) while the preview shows a day other than {@code day}'s today. */
    private void todayPillState(LocalDate selectedDay, boolean animate) {
        boolean away = !selectedDay.equals(Today.date());
        previewToday.set(away, animate);
        previewToday.setEnabled(away);
    }

    /**
     * The preview opens on a day that is not today, so both states of the calendar show at once: today in its own colour and another
     * day selected (the next day of that week, or the one before on the last day of it).
     */
    private LocalDate previewOpensOn(LocalDate selected) {
        LocalDate today = Today.date();
        if (!selected.equals(today)) return selected;
        List<MonthModel.Cell> week = previewWeek(today);
        int i = 0;
        for (int c = 0; c < 7; c++) if (week.get(c).date.equals(today)) i = c;
        return week.get(i < 6 ? i + 1 : i - 1).date;
    }

    /**
     * The preview: this week in the middle and the weeks around it just outside, so a sideways drag moves them with the finger and the
     * next week is already there to see (a finger to the right goes forward, as in the month). It lets go like a page: far enough or
     * fast enough carries on to the next week, otherwise it settles back.
     */
    private final class WeekPager extends FrameLayout {
        private final View[] rows = new View[3]; // the later week (at the left), this week, the earlier week (at the right)
        private float downX, downY, drag;
        private boolean swiping, settling;
        private VelocityTracker speed;

        WeekPager(View later, View now, View earlier) {
            super(ctx);
            rows[0] = later; rows[1] = now; rows[2] = earlier;
            for (View r : rows) addView(r, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }

        private int span() { return rows[1].getWidth(); }

        private void shift(float x) {
            drag = x;
            rows[0].setTranslationX(x - span());
            rows[1].setTranslationX(x);
            rows[2].setTranslationX(x + span());
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            shift(drag); // the neighbours wait just outside, once the width is known
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            if (settling) return true;
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); swiping = false; }
            else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && !swiping) startIfSideways(e);
            return swiping;
        }

        private void startIfSideways(MotionEvent e) {
            float dx = Math.abs(e.getX() - downX);
            if (dx > ViewConfiguration.get(ctx).getScaledTouchSlop() && dx > Math.abs(e.getY() - downY)) {
                swiping = true;
                getParent().requestDisallowInterceptTouchEvent(true);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (settling) return true;
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); swiping = false; } // a touch on no cell starts here
            if (speed == null) speed = VelocityTracker.obtain();
            speed.addMovement(e);
            if (action == MotionEvent.ACTION_MOVE) {
                if (!swiping) startIfSideways(e);
                if (swiping) shift(Math.max(-span(), Math.min(span(), e.getX() - downX)));
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                speed.computeCurrentVelocity(1000);
                float fling = speed.getXVelocity();
                speed.recycle();
                speed = null;
                boolean wasSwiping = swiping;
                swiping = false;
                if (wasSwiping) release(action == MotionEvent.ACTION_UP ? e.getX() - downX : 0, fling);
            }
            return true;
        }

        private void release(float dx, float fling) {
            boolean quick = Math.abs(fling) > Ui.dpi(ctx, Motion.FLING_DP);
            boolean far = quick || Math.abs(dx) > Math.min(span() * Motion.COMMIT_FRACTION, Ui.dpi(ctx, 96));
            int turn = !far ? 0 : (quick ? fling : dx) > 0 ? 1 : -1; // +1: forward
            settle(turn, previewDay.plusDays(7 * turn));
        }

        /** One page toward {@code target}, however far it is: the weeks beside this one are only the way there, so the far week is put in first. */
        void slideTo(LocalDate target, int turn) {
            CellView[] side = turn > 0 ? previewLater : previewEarlier;
            List<MonthModel.Cell> week = previewWeek(target);
            for (int c = 0; c < 7; c++) side[c].bind(week.get(c), previewStyle, previewTwoLines);
            settle(turn, target);
        }

        /** Carry the pager to the week {@code turn} pages away (0: back where it was), then show {@code target} as the preview week. */
        private void settle(int turn, LocalDate target) {
            float to = turn * span();
            Runnable done = () -> { settling = false; if (turn != 0) { previewDay = target; build(); } };
            if (!Motion.enabled(ctx) || span() == 0) { done.run(); return; }
            settling = true;
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(drag, to);
            a.setDuration(Motion.SETTLE_MIN + (long) ((Motion.SETTLE_MAX - Motion.SETTLE_MIN) * Math.abs(to - drag) / Math.max(1, span())));
            a.setInterpolator(Motion.DECELERATE);
            a.addUpdateListener(u -> shift((float) u.getAnimatedValue()));
            a.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator x) { done.run(); } });
            a.start();
        }
    }

    /** The seven cells of the week of {@code day}, drawn as the month shows them. */
    private List<MonthModel.Cell> previewWeek(LocalDate day) {
        MonthModel model = MonthModel.build(mode, MonthModel.monthStart(mode, day), day, Today.date());
        int row = 0;
        for (int i = 0; i < model.cells.size(); i++) if (model.cells.get(i).date.equals(day)) row = i / 7;
        return model.cells.subList(row * 7, row * 7 + 7);
    }

    private void heading(String s) {
        TextView t = Widgets.text(ctx, Type.BODY, Colors.PRIMARY, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText(s);
        Ui.heading(t);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dpi(ctx, 4), Ui.dpi(ctx, 16), Ui.dpi(ctx, 4), Ui.dpi(ctx, 8));
        column.addView(t, lp);
    }

    private LinearLayout card() {
        LinearLayout l = Widgets.card(ctx, 16);
        column.addView(l, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return l;
    }

    /** A real week of day cells drawn with the current choices, so every change shows at once. */
    private void preview() {
        heading("תצוגה מקדימה");
        LinearLayout card = card();
        CellStyle style = new CellStyle(tier, prefs.showOtherDate(), prefs.holidayStyle(), Tier.nudgeDp(76f));
        List<List<MonthModel.Cell>> weeks = java.util.Arrays.asList(previewWeek(previewDay.plusDays(7)), previewWeek(previewDay), previewWeek(previewDay.minusDays(7)));
        float maxWidth = (ctx.getResources().getDisplayMetrics().widthPixels - Ui.dpi(ctx, 24 + 16 + 16 + 18)) / 7f - Ui.dpi(ctx, 2);
        boolean two = false;
        CellView probe = new CellView(ctx);
        for (List<MonthModel.Cell> w : weeks) for (MonthModel.Cell cell : w) if (!cell.label.isEmpty() && probe.measureLabel(cell.label) > maxWidth) two = true;
        CellView[][] views = new CellView[3][];
        View[] rows = new View[3];
        for (int w = 0; w < 3; w++) {
            LinearLayout row = new LinearLayout(ctx);
            views[w] = new CellView[7];
            for (int c = 0; c < 7; c++) {
                MonthModel.Cell shown = weeks.get(w).get(c);
                CellView v = new CellView(ctx);
                v.bind(shown, style, two);
                v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                if (w == 1) {
                    v.setClickable(true);
                    v.setOnClickListener(x -> movePreview(shown.date)); // see how this day looks when it is selected
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 76), 1);
                lp.setMargins(Ui.dpi(ctx, 1.5f), 0, Ui.dpi(ctx, 1.5f), 0);
                row.addView(v, lp); // first child is Sunday, at the right
                views[w][c] = v;
            }
            rows[w] = row;
        }
        WeekPager pager = new WeekPager(rows[0], rows[1], rows[2]);
        pager.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8));
        pager.setBackground(Ui.round(ctx, Colors.GRID_GAP != 0 ? Colors.GRID_GAP : Colors.SURFACE, 12)); // the cells sit on the same colour as in the month
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        plp.setMargins(Ui.dpi(ctx, 8), Ui.dpi(ctx, 4), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8));
        previewStrip = pager;
        previewViews = views[1];
        previewLater = views[0];
        previewEarlier = views[2];
        previewStyle = style;
        previewTwoLines = two;
        List<MonthModel.Cell> week = weeks.get(1);
        pager.setContentDescription("תצוגה מקדימה של שבוע בלוח לפי ההגדרות, השבוע של " + week.get(0).date.getDayOfMonth() + "/" + week.get(0).date.getMonthValue() + ". החלקה לצדדים מחליפה שבוע");
        pager.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        // above the week, as the "today" button is above the month: the explanation on the right, the button on the left
        LinearLayout foot = new LinearLayout(ctx);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 4), Ui.dpi(ctx, 16), 0); // the button keeps off the card edge
        TextView cap = caption("כך ייראה השבוע לפי ההגדרות");
        cap.setPadding(Ui.dpi(ctx, 16), 0, Ui.dpi(ctx, 16), 0); // centred on the row with the pill
        foot.addView(cap, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        FillChip today = new FillChip(ctx, "היום", Type.BODY, 48, 36, "הצג את היום הנוכחי בתצוגה המקדימה");
        today.setAccessibilityDelegate(null); // a button, not a choice
        today.setOnClickListener(v -> movePreview(Today.date()));
        previewToday = today;
        todayPillState(previewDay, false);
        foot.addView(today, new LinearLayout.LayoutParams(today.widthFor(76), Ui.dpi(ctx, 48)));
        card.addView(foot);
        card.addView(pager, plp);
    }

    /**
     * The coming Friday's candle time with the minutes chosen below, added to {@code group}. The line is the same views every build, so
     * only the digits that changed (the hours, the minutes, or both) slide, later when fewer minutes are chosen; {@code animate} false
     * (opening) just shows it.
     */
    private void candleLine(LinearLayout group, boolean animate) {
        LocalDate f = Today.date();
        while (f.getDayOfWeek() != DayOfWeek.FRIDAY) f = f.plusDays(1);
        ShabbatLine.Moment mo = ShabbatLine.of(f.getYear(), f.getMonthValue(), f.getDayOfMonth());
        int minutes = prefs.candleMinutes();
        String time = mo == null || place == null ? "" : MomentTimes.time(mo, f, place, minutes);
        if (time.isEmpty()) return;
        if (candleRow == null) {
            candleRow = Widgets.row(ctx);
            candleRow.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 2), Ui.dpi(ctx, 16), Ui.dpi(ctx, 10));
            candlePrefix = Widgets.text(ctx, Type.TITLE, Colors.PRIMARY_TEXT, Typeface.create("sans-serif-medium", Typeface.BOLD));
            candleRow.addView(candlePrefix);
            candleClock = new Clock(ctx, Type.TITLE, Colors.PRIMARY_TEXT);
            candleRow.addView(candleClock);
            candlePrefix.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        if (candleRow.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) candleRow.getParent()).removeView(candleRow); // from the group of the last build
        group.addView(candleRow);
        candlePrefix.setText("בשישי הקרוב (" + f.getDayOfMonth() + "/" + f.getMonthValue() + "): " + mo.label + " ");
        int colon = time.indexOf(':');
        int now = Integer.parseInt(time.substring(0, colon)) * 60 + Integer.parseInt(time.substring(colon + 1));
        candleClock.set(now, shownCandleTime, animate);
        candleRow.setContentDescription(candlePrefix.getText() + time); // one stop for the whole line, not for its digits
        candleRow.setFocusable(true);
        shownCandleTime = now;
    }

    private void build() {
        boolean opening = shown.isEmpty(); // the first build of a screen has nothing to ease from
        bar.setTitle(page.title);
        column.removeAllViews();
        previewStrip = null; // only the display screen has one
        switch (page) {
            case DISPLAY: displayPage(); break;
            case SHABBAT: shabbatPage(opening); break;
            case EVENTS: eventsPage(); break;
            case UPDATES: updatesPage(); break;
            default: hub();
        }
    }

    /** The list of categories. A second line says what the page is for and never shows a choice made in it (it would go stale); only the updates row shows a live state. */
    private void hub() {
        LinearLayout settings = card();
        settings.addView(hubRow(R.drawable.ic_display, "תצוגה", "ערכת נושא, ניגודיות וחגים", () -> go(Page.DISPLAY)));
        settings.addView(Widgets.divider(ctx));
        settings.addView(hubRow(R.drawable.ic_shabbat, "שבת וחג", "זמן הדלקת נרות לפני השקיעה", () -> go(Page.SHABBAT)));
        settings.addView(Widgets.divider(ctx));
        settings.addView(hubRow(R.drawable.ic_book, "מסלולי לימוד", "בחירת הלימוד היומי", host::openCycles));
        settings.addView(Widgets.divider(ctx));
        settings.addView(hubRow(R.drawable.ic_bell, "תזכורות לזמני היום", "התראות לפני זמני היום", host::openReminders));
        LinearLayout more = card();
        ((LayoutParams) more.getLayoutParams()).topMargin = Ui.dpi(ctx, 12);
        more.addView(hubRow(R.drawable.ic_events_sync, "גיבוי ושחזור אירועים", "גיבוי לקובץ או שחזור ממנו", () -> go(Page.EVENTS)));
        more.addView(Widgets.divider(ctx));
        more.addView(hubRow(R.drawable.ic_updates, "עדכונים", host.updateWaiting() ? "יש גרסה חדשה" : "בדיקה אוטומטית ברקע או ידנית בלבד", () -> go(Page.UPDATES)));
        LinearLayout.LayoutParams cp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cp.topMargin = Ui.dpi(ctx, 12);
        if (CreditsCard.EDITION != null) column.addView(CreditsCard.editionCard(ctx, CreditsCard.EDITION), new LinearLayout.LayoutParams(cp)); // the publisher first, within the caps; never among the contributors
        column.addView(CreditsCard.build(ctx, CreditsCard.CONTRIBUTORS, host.sheet()), cp);
        column.addView(CreditsCard.versionLine(ctx));
    }

    private View hubRow(int icon, String title, String summary, Runnable open) {
        View row = Widgets.linkRow(ctx, icon, title, summary, open, Widgets.chevron(ctx));
        row.setContentDescription(title + ", " + summary);
        return row;
    }

    /** A row with only a title (an action, or a screen with nothing chosen in it, which then gets a chevron): the same padding as a row with a summary line. */
    private View plainRow(int icon, String title, Runnable click, View... end) {
        LinearLayout row = Widgets.linkRow(ctx, icon, title, null, click, end);
        row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 10), Ui.dpi(ctx, 16), Ui.dpi(ctx, 10));
        return row;
    }

    private void displayPage() {
        preview();
        heading("תצוגת הלוח");
        LinearLayout card = card();

        if (tier != Tier.D) {
            String other = mode == MonthModel.Mode.HEBREW ? "הצג גם את התאריך הלועזי" : "הצג גם את התאריך העברי";
            card.addView(switchRow("other", other, "מופיע בקטן בתוך כל יום", prefs.showOtherDate(), () -> {
                prefs.setShowOtherDate(!prefs.showOtherDate());
                changed();
            }));
        } else {
            card.addView(caption("במסך בגודל הזה, או עם גופן גדול, לא נכנסים התאריך הנוסף ושמות החגים. אפשר להשתמש בנקודה או להסתיר."));
        }

        card.addView(Widgets.divider(ctx));
        LinearLayout hol = group(card, "שמות חגים בלוח", null);
        String style = prefs.holidayStyle();
        boolean small = tier == Tier.C || tier == Tier.D;
        if (small && style.equals(Prefs.HOL_NAME)) style = Prefs.HOL_DOT; // shown as "dot" here; the saved choice stays "name"
        hol.addView(radio("hol:none", "לא להציג", "את שם החג תראה למטה כשתלחץ על היום", style.equals(Prefs.HOL_NONE), () -> { prefs.setHolidayStyle(Prefs.HOL_NONE); changed(); }));
        hol.addView(radio("hol:dot", "נקודה", "נקודה קטנה בתוך היום. את השם תראה למטה", style.equals(Prefs.HOL_DOT), () -> { prefs.setHolidayStyle(Prefs.HOL_DOT); changed(); }));
        if (!small) hol.addView(radio("hol:name", "שם החג", "השם כתוב בתוך היום", style.equals(Prefs.HOL_NAME), () -> { prefs.setHolidayStyle(Prefs.HOL_NAME); changed(); }));
        else if (tier == Tier.C) hol.addView(caption("שמות מלאים של חגים לא נכנסים במסך בגודל הזה או עם גופן גדול, ולכן מוצגת נקודה."));
        lookCard();
    }

    /** The look: palette, theme, contrast. Below what the calendar shows, which sits next to the preview. */
    private void lookCard() {
        heading("מראה");
        LinearLayout look = card();
        look.addView(Widgets.linkRow(ctx, R.drawable.ic_palette, "פלטת צבעים", PALETTES[prefs.palette()], this::pickPalette, Widgets.chevron(ctx)));
        look.addView(Widgets.divider(ctx));
        look.addView(Widgets.linkRow(ctx, R.drawable.ic_sun_moon, "ערכת נושא", THEMES[prefs.theme()], this::pickTheme, Widgets.chevron(ctx)));
        look.addView(Widgets.divider(ctx));
        look.addView(switchRow("contrast", "ניגודיות גבוהה", "טקסט, קווים וצבעים חזקים יותר", prefs.highContrast(), () -> {
            prefs.setHighContrast(!prefs.highContrast());
            host.lookChanged();
        }));
    }

    private void pickPalette() {
        List<ChoiceSheets.Item> items = new ArrayList<>();
        for (int v : PALETTE_ORDER) items.add(ChoiceSheets.Item.choice(v, PALETTES[v], PALETTE_HELP[v]).dots(Colors.sample(v)));
        new ChoiceSheets(ctx, host.sheet()).options("פלטת צבעים", items, prefs.palette(), v -> {
            if (v == prefs.palette()) return;
            prefs.setPalette(v);
            host.lookChanged();
        });
    }

    private void pickTheme() {
        List<ChoiceSheets.Item> items = new ArrayList<>();
        for (int v : THEME_ORDER) items.add(ChoiceSheets.Item.choice(v, THEMES[v], THEME_HELP[v]));
        new ChoiceSheets(ctx, host.sheet()).options("ערכת נושא", items, prefs.theme(), v -> {
            if (v == prefs.theme()) return;
            prefs.setTheme(v);
            host.lookChanged();
        });
    }

    private void shabbatPage(boolean opening) {
        LinearLayout card = card();
        LinearLayout candle = group(card, "הדלקת נרות בערב שבת", "כמה דקות לפני השקיעה");
        candleLine(candle, !opening);
        int cur = prefs.candleMinutes();
        boolean custom = prefs.candleCustom();
        int[] presets = {18, 20, 22, 30, 40};
        String[] help = {"ברירת מחדל", "נהוג בתל אביב", "כמו בלוחות מודפסים רבים", "נהוג בחיפה", "נהוג בירושלים"};
        for (int i = 0; i < presets.length; i++) {
            final int m = presets[i];
            candle.addView(radio("candle:" + m, m + " דקות", help[i], !custom && cur == m, () -> { prefs.setCandle(m, false); changed(); }));
        }
        candle.addView(radio("candle:custom", "מותאם אישית (" + Prefs.CANDLE_MIN + "–" + Prefs.CANDLE_MAX + ")", custom ? cur + " דקות לפני השקיעה" : "קבע את מספר הדקות בעצמך",
                custom, () -> { prefs.setCandle(cur, true); changed(); }));
        boolean move = (custom ? shown.put("stepper", true) == null : shown.remove("stepper") != null) && !opening; // the stepper unfolds when "custom" is picked and folds away when a preset is
        if (custom || move) {
            View st = stepper(cur);
            if (move && custom) st.setVisibility(View.GONE);
            candle.addView(st);
            if (move) Motion.reveal(st, custom);
        }
    }

    private void eventsPage() {
        LinearLayout events = card();
        events.addView(plainRow(R.drawable.ic_export, "ייצוא אירועים", host::exportEvents));
        events.addView(Widgets.divider(ctx));
        events.addView(plainRow(R.drawable.ic_import, "ייבוא אירועים", host::importEvents));
    }

    private void updatesPage() {
        LinearLayout updates = card();
        updates.addView(updateRow());
        updates.addView(Widgets.divider(ctx));
        LinearLayout auto = group(updates, "מתי לבדוק עדכונים?", "הבדיקה היא מול דף הגרסאות ב־GitHub");
        auto.addView(radio("upd:open", "בפתיחת האפליקציה", "פעם ביום לכל היותר", prefs.updateAuto(), () -> { prefs.setUpdateAuto(true); changed(); }));
        auto.addView(radio("upd:manual", "ידנית בלבד", "רק כשתלחצו על \"בדיקת עדכונים\"", !prefs.updateAuto(), () -> { prefs.setUpdateAuto(false); changed(); }));
    }

    private View updateRow() {
        View row = Widgets.linkRow(ctx, R.drawable.ic_updates, "בדיקת עדכונים", host.updateStatus(), host::checkUpdate);
        row.setContentDescription("בדיקת עדכונים, " + host.updateStatus());
        return row;
    }

    private LinearLayout group(LinearLayout parent, String title, String subtitle) {
        LinearLayout g = new LinearLayout(ctx);
        g.setOrientation(VERTICAL);
        g.addView(Widgets.cardTitle(ctx, title, subtitle == null ? 2 : 0));
        if (subtitle != null) {
            TextView s = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
            s.setText(subtitle);
            s.setPadding(Ui.dpi(ctx, 16), 0, Ui.dpi(ctx, 16), Ui.dpi(ctx, 4));
            g.addView(s);
        }
        g.setPadding(0, 0, 0, Ui.dpi(ctx, 4)); // with each option's own 2 dp: 6 dp between the last highlight and the card's edge
        parent.addView(g, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return g;
    }

    private TextView caption(String s) {
        TextView t = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        t.setText(s);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 8), Ui.dpi(ctx, 16), Ui.dpi(ctx, 14));
        return t;
    }

    /** The shared switch row; it eases from what the previous build of this screen showed. */
    private View switchRow(String key, String title, String help, boolean on, Runnable toggle) {
        Boolean was = shown.put(key, on);
        SwitchRow r = new SwitchRow(ctx, title, help, was == null ? on : was, toggle);
        if (was != null && was != on) r.set(on, help, true);
        return r;
    }

    /** The shared radio row (the same one the event form and the reminders use); it eases from what the previous build showed. */
    private View radio(String key, String title, String help, boolean sel, Runnable pick) {
        Boolean was = shown.put(key, sel);
        OptionRow r = new OptionRow(ctx, title, help, was == null ? sel : was, pick);
        if (was != null && was != sel) r.select(sel, true);
        return Widgets.inset(r);
    }

    /** -5, -1, number, +1, +5 (the same look as the date picker's quick jump). */
    private View stepper(int value) {
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 4), Ui.dpi(ctx, 16), Ui.dpi(ctx, 16));
        row.addView(stepButton("−5", "הפחת 5 דקות", value - 5));
        row.addView(stepButton("−1", "הפחת דקה", value - 1));
        TextView num = Widgets.text(ctx, Type.XLARGE, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        num.setText(value + " דק׳");
        num.setGravity(Gravity.CENTER);
        num.setBackground(Ui.round(ctx, Colors.SURFACE, 28));
        num.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(Ui.dpi(ctx, 112), Ui.dpi(ctx, 56));
        np.setMargins(Ui.dpi(ctx, 4), 0, Ui.dpi(ctx, 4), 0);
        row.addView(num, np);
        row.addView(stepButton("+1", "הוסף דקה", value + 1));
        row.addView(stepButton("+5", "הוסף 5 דקות", value + 5));
        return row;
    }

    private View stepButton(String label, String description, int target) {
        TextView b = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        b.setText(label);
        b.setTextDirection(View.TEXT_DIRECTION_LTR);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Widgets.ring(ctx, 0x00000000, Colors.OUTLINE, 24));
        b.setContentDescription(description);
        b.setClickable(true);
        b.setOnClickListener(v -> { prefs.setCandle(Prefs.clampCandle(target), true); changed(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 48), 1);
        lp.setMargins(Ui.dpi(ctx, 2), 0, Ui.dpi(ctx, 2), 0);
        b.setLayoutParams(lp);
        return b;
    }
}
