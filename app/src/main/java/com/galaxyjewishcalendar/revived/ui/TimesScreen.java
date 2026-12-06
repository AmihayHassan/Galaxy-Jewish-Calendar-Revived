package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.zmanim.ZmanimRows;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

/** "Times of day" card: one day, Or HaChaim only. Key moments have a muted tint and a dot; today has a "now" divider that moves with the clock. Lives in a {@link Sheet}. */
public final class TimesScreen {
    private final Context ctx;
    private final Sheet sheet;
    private final LinearLayout list;
    private final TextView dayLine, gregLine;
    private TextView placeName, lat, lon, elev;
    private LinearLayout card, row, details;
    private ImageView chevron;
    private boolean expanded; // collapsed to start with; kept while the app runs
    private final LinearLayout col;

    /** What the card does with reminders: open the list; say what a time already has; create one in two taps; open the full form. */
    public interface Reminders {
        void openList();
        /** Short words for what this time already has ("5 דקות אחרי · כל יום"), or "". */
        String labelFor(String key);
        /** The offset used last: {after ? 1 : 0, minutes}. */
        int[] lastOffset();
        /** {@code onceDay} null = every day; otherwise once, on that day. */
        void create(String key, boolean after, int minutes, java.time.LocalDate onceDay);
        /** The full form, prefilled; the day is offered as the once-day. */
        void more(String key, boolean after, int minutes, java.time.LocalDate day);
    }

    private Reminders reminders;

    public void setReminders(Reminders r) { reminders = r; }

    public TimesScreen(Context c, Sheet sheet) {
        ctx = c;
        this.sheet = sheet;
        col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView method = Widgets.text(ctx, 15, Colors.MUTED, Typeface.DEFAULT); // under the title, centred and bright enough not to be skipped: it says why these times can differ from other sites
        method.setText("חישוב לפי שיטת אור החיים");
        method.setGravity(Gravity.CENTER);
        method.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 4), Ui.dpi(c, 12), Ui.dpi(c, 14));
        col.addView(method);
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dpi(c, 8), 0, Ui.dpi(c, 8), Ui.dpi(c, 16));
        dayLine = Widgets.text(ctx, 20, Colors.WHITE, Typeface.DEFAULT_BOLD);
        gregLine = Widgets.text(ctx, 15, Colors.GRAY, Typeface.DEFAULT);
        head.addView(dayLine);
        head.addView(gregLine);
        col.addView(head);
        col.addView(placeCard(c), cardParams(c));
        list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        col.addView(list);
    }

    private static LinearLayout.LayoutParams cardParams(Context c) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMargins(Ui.dpi(c, 8), 0, Ui.dpi(c, 8), Ui.dpi(c, 12));
        return p;
    }

    /**
     * The place card. Collapsed to start with: only the row (pin, name, chevron) shows; tapping it opens the details under it (latitude,
     * longitude, elevation) and tapping again closes them. The choice is remembered while the app runs.
     */
    private LinearLayout placeCard(Context c) {
        card = Widgets.column(c);
        card.setBackground(Ui.round(c, Colors.BAR, 16));
        row = Widgets.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dpi(c, 64));
        row.setPadding(Ui.dpi(c, 14), Ui.dpi(c, 12), Ui.dpi(c, 14), Ui.dpi(c, 12));
        row.setClickable(true);
        row.setFocusable(true);
        row.setForeground(Ui.ripple(c, 0x00000000, 16));
        ImageView pin = new ImageView(c);
        pin.setImageResource(R.drawable.ic_pin);
        pin.setScaleType(ImageView.ScaleType.CENTER);
        pin.setBackground(Ui.round(c, Colors.SELECTED, 10));
        pin.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(pin, new LinearLayout.LayoutParams(Ui.dpi(c, 40), Ui.dpi(c, 40)));
        placeName = Widgets.text(ctx, 18, Colors.WHITE, Typeface.DEFAULT_BOLD);
        placeName.setPadding(0, 0, Ui.dpi(c, 14), 0); // right = start (the pin side) in this always right-to-left screen: the gap goes between pin and name
        placeName.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(placeName, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1)); // wraps to two lines at a big font
        chevron = new ImageView(c);
        chevron.setImageResource(R.drawable.ic_chev_down);
        chevron.setColorFilter(Colors.MUTED);
        chevron.setScaleType(ImageView.ScaleType.CENTER);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(chevron, new LinearLayout.LayoutParams(Ui.dpi(c, 32), Ui.dpi(c, 32)));
        row.setOnClickListener(v -> setExpanded(!expanded, true));
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
                info.addAction(expanded ? android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_COLLAPSE
                        : android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_EXPAND);
            }

            @Override public boolean performAccessibilityAction(View host, int action, android.os.Bundle args) {
                if (action == android.view.accessibility.AccessibilityNodeInfo.ACTION_EXPAND && !expanded) { setExpanded(true, true); return true; }
                if (action == android.view.accessibility.AccessibilityNodeInfo.ACTION_COLLAPSE && expanded) { setExpanded(false, true); return true; }
                return super.performAccessibilityAction(host, action, args);
            }
        });
        card.addView(row);
        details = Widgets.column(c);
        details.setPadding(Ui.dpi(c, 16), 0, Ui.dpi(c, 16), Ui.dpi(c, 14));
        details.setVisibility(View.GONE);
        details.setFocusable(true); // one TalkBack stop, with the full words
        View line = new View(c);
        line.setBackgroundColor(Widgets.EDGE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(c, 1));
        lp.setMargins(0, 0, 0, Ui.dpi(c, 12));
        details.addView(line, lp);
        boolean big = c.getResources().getConfiguration().fontScale >= 1.3f; // three columns would squeeze: stack them
        LinearLayout cells = Widgets.row(c);
        if (big) cells.setOrientation(LinearLayout.VERTICAL);
        lat = cell(c, cells, "קו רוחב", false, big, 1.3f);
        lon = cell(c, cells, "קו אורך", true, big, 1.3f);
        elev = cell(c, cells, "גובה", true, big, 1f);
        details.addView(cells);
        card.addView(details, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private void setExpanded(boolean open, boolean animate) {
        expanded = open;
        if (animate) {
            Motion.reveal(details, open);
            chevron.animate().cancel();
            chevron.animate().rotation(open ? 180f : 0f).setDuration(Motion.duration(ctx, Motion.CONTROL)).setInterpolator(Motion.FAST_OUT_SLOW_IN).start();
        } else {
            details.setVisibility(open ? View.VISIBLE : View.GONE);
            chevron.setRotation(open ? 180f : 0f);
        }
        describeRow();
        row.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_CLICKED);
    }

    private void describeRow() {
        if (row != null && placeName != null) row.setContentDescription("מיקום: " + placeName.getText() + (expanded ? ", מורחב" : ", מכווץ. הקשה מציגה קו רוחב, קו אורך וגובה"));
    }

    /** "31.768°" without a sign (the direction letter says north/south, east/west). */
    private static String degrees(double v) { return String.format(Locale.US, "%.3f°", Math.abs(v)); }

    private TextView cell(Context c, LinearLayout into, String label, boolean divider, boolean stacked, float weight) {
        LinearLayout cell = Widgets.column(c);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView l = Widgets.text(ctx, 14, Colors.MUTED, Typeface.DEFAULT);
        TextView v = Widgets.text(ctx, 17, Colors.WHITE, Typeface.DEFAULT_BOLD);
        v.setPadding(0, Ui.dpi(c, 3), 0, 0);
        l.setText(label);
        l.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        l.setGravity(Gravity.CENTER); // a column's children fill its width: centre the text itself
        v.setGravity(Gravity.CENTER);
        v.setSingleLine();
        v.setTextDirection(View.TEXT_DIRECTION_RTL); // number, degree sign, then the direction letter, in that reading order
        cell.addView(l);
        cell.addView(v);
        if (divider && !stacked) {
            View d = new View(c);
            d.setBackgroundColor(Widgets.EDGE);
            into.addView(d, new LinearLayout.LayoutParams(Ui.dpi(c, 1), LinearLayout.LayoutParams.MATCH_PARENT));
        }
        into.addView(cell, stacked ? new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                : new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)); // the two coordinates are wider: their value has a direction word
        return v;
    }

    /** The fixed title row: the same bar as every page, without its fill. */
    private View titleBar() {
        TopBar bar = new TopBar(ctx, R.drawable.ic_close, "סגירה", sheet::dismiss, false);
        bar.setTitle("זמני היום");
        bar.setLayoutParams(TopBar.size(ctx));
        if (reminders != null) {
            ImageView b = new ImageView(ctx);
            b.setImageResource(R.drawable.ic_bell);
            b.setColorFilter(Colors.ACCENT);
            b.setScaleType(ImageView.ScaleType.CENTER);
            b.setBackground(Ui.ripple(ctx, 0x00000000, 24));
            b.setClickable(true);
            b.setContentDescription("תזכורות לזמני היום");
            b.setOnClickListener(v -> reminders.openList()); // the list slides over this card, and going back returns here
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 48), Ui.dpi(ctx, 48));
            lp.setMarginEnd(Ui.dpi(ctx, 12));
            bar.addView(b, lp);
        }
        return bar;
    }

    private static int tint(String kind) {
        switch (kind) {
            case "sun": return 0x21F5B93A;
            case "mid": return 0x2187CEEB;
            case "set": return 0x29D9603B;
            case "night": return 0x21B07CD6;
            case "night2": return 0x1A7846A0;
            case "dark": return 0x61000000;
            default: return 0x00000000;
        }
    }

    private static int dot(String kind) {
        switch (kind) {
            case "sun": return 0xFFF5B93A;
            case "mid": return 0xFF87CEEB;
            case "set": return 0xFFE8794A;
            case "night": return 0xFFB07CD6;
            case "night2": return 0xFF9468BC;
            case "dark": return 0xFF8A93A3;
            default: return 0xFF3D424D;
        }
    }

    /** Only set by debug builds (screenshots, tests): pretend it is this time of day. */
    public LocalTime fakeNow;

    private LocalDate shownDay;
    private GeoLocation shownWhere;
    private boolean shownToday, ticking;

    public void show(LocalDate day, GeoLocation where, boolean isToday) {
        shownDay = day;
        shownWhere = where;
        shownToday = isToday;
        openKey = null;
        LinearLayout body = sheet.body();
        if (col.getParent() != null) ((android.view.ViewGroup) col.getParent()).removeView(col);
        sheet.header().addView(titleBar());
        sheet.showCloseButton();
        body.addView(col);
        sheet.claim(this);
        build(true);
        sheet.show();
        if (isToday && !ticking) { ticking = true; sheet.postDelayed(tick, msToNextMinute()); }
    }

    /** The last row, "midnight", belongs to the end of the day but its clock reading is just after 00:00: count it as 24:xx so "now" can sit before it. */
    static int eff(ZmanimRows.Row r) { return r.kind.equals("dark") && r.minutes != -1 && r.minutes < 360 ? r.minutes + 1440 : r.minutes; }

    private static long msToNextMinute() { return 60_000L - (System.currentTimeMillis() % 60_000L) + 50; }

    /** Once a minute while this card is on show: the "now" line moves on and the rows that have passed dim, without moving the scroll position. */
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!sheet.isShowing(TimesScreen.this)) { ticking = false; return; }
            build(false);
            sheet.postDelayed(this, msToNextMinute());
        }
    };

    private void build(boolean scrollToNow) {
        LocalDate day = shownDay;
        GeoLocation where = shownWhere;
        boolean isToday = shownToday;
        dayLine.setText(MonthModel.dayName(day) + " · " + MonthModel.hebrewFull(day));
        gregLine.setText(MonthModel.gregorianFull(day));
        placeName.setText(where.getLocationName());
        double la = where.getLatitude(), lo = where.getLongitude();
        String laDir = la >= 0 ? "צפון" : "דרום", loDir = lo >= 0 ? "מזרח" : "מערב"; // a word, never a minus sign
        lat.setText(degrees(la) + " " + (la >= 0 ? "צ׳" : "ד׳")); // abbreviations only (no room for words); no-break space so the letter never wraps alone
        lon.setText(degrees(lo) + " " + (lo >= 0 ? "מז׳" : "מע׳"));
        long el = Math.round(where.getElevation());
        elev.setText(el + " מ׳"); // metres, short (the user's call; the experts preferred "מטר")
        describeRow();
        details.setContentDescription(String.format(Locale.US, "קו רוחב %.3f מעלות %s, קו אורך %.3f מעלות %s, גובה מעל פני הים %d מטרים",
                Math.abs(la), laDir, Math.abs(lo), loDir, el));

        list.removeAllViews();
        panels.clear();
        chevrons.clear();
        remLines.clear();
        List<ZmanimRows.Row> rows = ZmanimRows.of(day, where);
        LocalTime now = fakeNow != null ? fakeNow : Today.time();
        int nowMin = now.getHour() * 60 + now.getMinute();
        String hhmm = String.format(Locale.US, "%02d:%02d", now.getHour(), now.getMinute());
        boolean placed = false;
        View nowView = null;
        for (ZmanimRows.Row r : rows) {
            if (isToday && !placed && eff(r) > nowMin) {
                placed = true;
                nowView = nowDivider(hhmm);
                list.addView(nowView);
            }
            if (!r.section.isEmpty()) {
                TextView s = Widgets.text(ctx, 14, Colors.ACCENT, Typeface.create("sans-serif-medium", Typeface.BOLD));
                s.setText(r.section);
                Ui.heading(s);
                s.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 14), Ui.dpi(ctx, 8), Ui.dpi(ctx, 4));
                list.addView(s);
            }
            list.addView(row(r, isToday && r.minutes != -1 && eff(r) <= nowMin));
        }
        if (isToday && !placed) { nowView = nowDivider(hhmm); list.addView(nowView); } // after every row (the last one has no time)
        if (!scrollToNow) return;
        if (isToday && nowView != null) {
            final View target = nowView;
            col.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() { // once the rows have their places
                @Override public void onGlobalLayout() {
                    col.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    sheet.scrollBodyTo(Math.max(0, list.getTop() + target.getTop() - Ui.dpi(ctx, 160))); // instant, never smooth
                }
            });
        } else {
            sheet.scrollBodyTo(0);
        }
    }

    private static final int[] QUICK = {5, 10, 15, 30, 60};
    private String openKey; // the one time whose reminder options are open; kept across the minute tick
    private boolean xAfter = true;
    private int xMinutes = 5;
    private final java.util.Map<String, LinearLayout> panels = new java.util.HashMap<>();
    private final java.util.Map<String, ImageView> chevrons = new java.util.HashMap<>();
    private final java.util.Map<String, TextView> remLines = new java.util.HashMap<>();

    /** One time of the day: tap to open its reminder options (before/after, minutes, once for this day or every day). */
    private View row(ZmanimRows.Row r, boolean past) {
        boolean expandable = reminders != null && !r.key.isEmpty();
        String has = expandable ? reminders.labelFor(r.key) : "";
        LinearLayout item = new LinearLayout(ctx);
        item.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ip.topMargin = Ui.dpi(ctx, 3);
        item.setLayoutParams(ip);

        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dpi(ctx, 56));
        row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 8), Ui.dpi(ctx, 16), Ui.dpi(ctx, 8));
        row.setBackground(Ui.round(ctx, tint(r.kind), 12));
        item.setAlpha(past ? 0.85f : 1f); // past rows are only slightly dimmer (weak eyesight)
        row.setFocusable(true);
        boolean open = expandable && r.key.equals(openKey);
        row.setContentDescription(r.name + (r.sub.isEmpty() ? "" : ", " + r.sub) + ", " + r.time + (has.isEmpty() ? "" : ", " + has) + (expandable ? (open ? ", מורחב" : ", לחצו להוספת תזכורת") : ""));

        View dotView = new View(ctx);
        dotView.setBackground(Ui.round(ctx, dot(r.kind), 5));
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 10), Ui.dpi(ctx, 10));
        dp.setMarginEnd(Ui.dpi(ctx, 14));
        row.addView(dotView, dp);

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        boolean key = r.kind.equals("sun") || r.kind.equals("mid") || r.kind.equals("set");
        TextView name = Widgets.text(ctx, 17, Colors.WHITE, Typeface.create("sans-serif-medium", key ? Typeface.BOLD : Typeface.NORMAL));
        name.setText(r.name);
        texts.addView(name);
        if (!r.sub.isEmpty()) {
            TextView sub = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
            sub.setText(r.sub);
            texts.addView(sub);
        }
        if (expandable) { // the reminder line: what this time has; while its options are open, what they would make
            TextView rem = Widgets.text(ctx, 14, Colors.ACCENT, Widgets.bold());
            rem.setTag(has);
            setLine(rem, open ? preview() : has);
            texts.addView(rem);
            remLines.put(r.key, rem);
            if (r.key.equals(justChanged)) { // just set: it fades in
                justChanged = null;
                if (Motion.enabled(ctx)) {
                    rem.setAlpha(0f);
                    rem.setTranslationY(Ui.dpi(ctx, 4));
                    rem.animate().alpha(1f).translationY(0f).setDuration(Motion.ROW_IN).setInterpolator(Motion.LINEAR_OUT_SLOW_IN).start();
                }
            }
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView time = Widgets.text(ctx, 20, Colors.WHITE, Typeface.create("sans-serif-medium", key ? Typeface.BOLD : Typeface.NORMAL));
        time.setText(r.time);
        time.setTextDirection(View.TEXT_DIRECTION_LTR);
        time.setFontFeatureSettings("tnum");
        row.addView(time);
        item.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        if (expandable) {
            ImageView chev = new ImageView(ctx);
            chev.setImageResource(R.drawable.ic_chev_down);
            chev.setColorFilter(Colors.MUTED);
            chev.setScaleType(ImageView.ScaleType.CENTER);
            chev.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            chev.setRotation(open ? 180f : 0f);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 28), Ui.dpi(ctx, 28));
            cp.setMarginStart(Ui.dpi(ctx, 6));
            row.addView(chev, cp);
            chevrons.put(r.key, chev);
            LinearLayout panel = Widgets.column(ctx);
            panel.setBackground(Ui.round(ctx, Colors.BAR, 12));
            panel.setPadding(Ui.dpi(ctx, 14), Ui.dpi(ctx, 14), Ui.dpi(ctx, 14), Ui.dpi(ctx, 10));
            panel.setVisibility(View.GONE);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            pp.topMargin = Ui.dpi(ctx, 3);
            item.addView(panel, pp);
            panels.put(r.key, panel);
            if (open) { buildPanel(panel, r); panel.setVisibility(View.VISIBLE); }
            row.setClickable(true);
            row.setForeground(Ui.ripple(ctx, 0x00000000, 12));
            row.setOnClickListener(v -> toggle(r));
        }
        return item;
    }

    // The open panel's controls are built once and changed in place, so every change can animate.
    private Segmented side;
    private final FrameLayout[] chips = new FrameLayout[QUICK.length];
    private TextView onceBtn;
    private LinearLayout chipsBox;
    private boolean xExact, onceOn;
    private ZmanimRows.Row panelRow;
    private String justChanged; // the time whose reminder was just set: its new subtitle fades in

    /** Opens this time's options and closes the one that was open. */
    private void toggle(ZmanimRows.Row r) {
        String old = openKey;
        openKey = r.key.equals(old) ? null : r.key;
        if (old != null) closePanel(old);
        if (openKey == null) return;
        int[] last = reminders.lastOffset();
        xExact = last[1] == 0;
        xAfter = xExact || last[0] == 1;
        xMinutes = xExact ? 5 : last[1];
        LinearLayout p = panels.get(openKey);
        buildPanel(p, r);
        setLine(remLines.get(openKey), preview());
        Motion.reveal(p, true);
        final String shown = openKey;
        sheet.postDelayed(() -> { if (shown.equals(openKey) && p.isAttachedToWindow()) sheet.scrollIntoView(p, Ui.dpi(ctx, 16)); }, Motion.duration(ctx, 300) + 40); // once it has grown
        ImageView c = chevrons.get(openKey);
        c.animate().cancel();
        c.animate().rotation(180f).setDuration(Motion.duration(ctx, Motion.CONTROL)).setInterpolator(Motion.FAST_OUT_SLOW_IN).start();
    }

    private void closePanel(String key) {
        LinearLayout p = panels.get(key);
        if (p != null) Motion.reveal(p, false);
        TextView line = remLines.get(key);
        if (line != null) setLine(line, (String) line.getTag()); // back to what is saved
        ImageView c = chevrons.get(key);
        if (c != null) { c.animate().cancel(); c.animate().rotation(0f).setDuration(Motion.duration(ctx, Motion.CONTROL)).setInterpolator(Motion.FAST_OUT_SLOW_IN).start(); }
    }

    /** The reminder line while the options are open: what they would make (the repetition is chosen by the button). */
    private String preview() { return "תזכורת: " + ZmanReminderText.offset(xExact || xAfter, xExact ? 0 : xMinutes); }

    private static void setLine(TextView t, String s) {
        t.setText(s);
        t.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private int mode() { return xExact ? 1 : xAfter ? 2 : 0; } // לפני | בזמן | אחרי (right to left)

    /** The options under an open time: before / at the time / after, how many minutes, then once (for the day on show) or every day. */
    private void buildPanel(LinearLayout p, ZmanimRows.Row r) {
        p.removeAllViews();
        panelRow = r;
        side = new Segmented(ctx, new String[] {"לפני", "בזמן", "אחרי"}, 44);
        side.select(mode(), false);
        side.setOnPick(i -> { xExact = i == 1; if (i != 1) xAfter = i == 2; refreshPanel(true); });
        p.addView(side, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        chipsBox = Widgets.column(ctx); // gone altogether on "בזמן": there are no minutes to choose
        chipsBox.setVisibility(xExact ? View.GONE : View.VISIBLE);
        Widgets.gap(ctx, chipsBox, 10);
        LinearLayout row = Widgets.row(ctx);
        for (int i = 0; i < QUICK.length; i++) {
            final int m = QUICK[i];
            boolean on = !xExact && m == xMinutes;
            FrameLayout c = new FrameLayout(ctx); // a ring, with the accent fill fading in over it when chosen
            c.setBackground(Widgets.ring(ctx, 0x00000000, Widgets.EDGE, 22));
            View fill = new View(ctx);
            fill.setBackground(Ui.round(ctx, Colors.ACCENT, 22));
            fill.setAlpha(on ? 1f : 0f);
            c.addView(fill, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            TextView t = Widgets.text(ctx, 15, on ? Colors.ON_ACCENT : Colors.WHITE, Widgets.bold());
            t.setText(String.valueOf(m));
            t.setGravity(Gravity.CENTER);
            c.addView(t, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            c.setForeground(Ui.ripple(ctx, 0x00000000, 22));
            c.setClickable(true);
            c.setContentDescription(m + " דקות");
            c.setOnClickListener(v -> { xMinutes = m; refreshPanel(true); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 44), 1);
            lp.setMargins(Ui.dpi(ctx, 3), 0, Ui.dpi(ctx, 3), 0);
            row.addView(c, lp);
            chips[i] = c;
        }
        chipsBox.addView(row);
        p.addView(chipsBox, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        Widgets.gap(ctx, p, 12);
        onceBtn = Widgets.primary(ctx, "", 52);
        onceBtn.setOnClickListener(v -> { if (onceOn) done(panelRow, shownDay); });
        updateOnce(false);
        p.addView(onceBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(ctx, 52)));
        Widgets.gap(ctx, p, 8);
        TextView daily = Widgets.outline(ctx, "כל יום", Colors.WHITE, 52);
        daily.setOnClickListener(v -> done(panelRow, null));
        p.addView(daily, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(ctx, 52)));
        Widgets.gap(ctx, p, 4);
        TextView more = Widgets.text(ctx, 16, Colors.ACCENT, Widgets.bold());
        more.setText("אפשרויות נוספות");
        more.setGravity(Gravity.CENTER);
        more.setMinHeight(Ui.dpi(ctx, 48));
        more.setClickable(true);
        more.setBackground(Ui.ripple(ctx, 0x00000000, 24));
        more.setOnClickListener(v -> reminders.more(panelRow.key, xExact || xAfter, xExact ? 0 : xMinutes, shownDay));
        p.addView(more, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(ctx, 48)));
    }

    /** A choice changed: the segment glides, the chosen chip fades in and the old one out, the once button fades to what is possible. */
    private void refreshPanel(boolean animate) {
        side.select(mode(), animate);
        Motion.reveal(chipsBox, !xExact);
        TextView line = remLines.get(openKey);
        setLine(line, preview());
        if (animate && Motion.enabled(ctx)) { line.setAlpha(0.4f); line.animate().alpha(1f).setDuration(Motion.TEXT_IN).start(); }
        for (int i = 0; i < chips.length; i++) {
            boolean on = !xExact && QUICK[i] == xMinutes;
            View fill = chips[i].getChildAt(0);
            TextView t = (TextView) chips[i].getChildAt(1);
            int to = on ? Colors.ON_ACCENT : Colors.WHITE, from = t.getCurrentTextColor();
            fill.animate().cancel();
            if (!animate || !Motion.enabled(ctx)) { fill.setAlpha(on ? 1f : 0f); t.setTextColor(to); continue; }
            fill.animate().alpha(on ? 1f : 0f).setDuration(Motion.CONTROL).setInterpolator(Motion.FAST_OUT_SLOW_IN).start();
            android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(Motion.CONTROL);
            a.addUpdateListener(u -> t.setTextColor(AmtView.mix(from, to, (float) u.getAnimatedValue())));
            a.start();
        }
        updateOnce(animate);
    }

    /** The once button says the clock time it would ring at; a moment that has passed cannot be chosen (it would never ring). */
    private void updateOnce(boolean animate) {
        ZmanimRows.Row r = panelRow;
        long at = r.millis < 0 ? -1 : r.millis + (xExact ? 0 : (xAfter ? 1 : -1) * xMinutes * 60000L);
        boolean can = at > Today.millis();
        onceOn = can;
        String dayWord = shownToday ? "היום" : ZmanReminderText.shortDay(shownDay);
        String clock = can ? String.format(Locale.US, "%tR", java.time.Instant.ofEpochMilli(at).atZone(shownWhere.getTimeZone().toZoneId())) : "";
        onceBtn.setText(can ? "פעם אחת · " + dayWord + ", " + clock : "השעה עברה");
        onceBtn.setContentDescription(can ? "תזכורת פעם אחת, " + dayWord + ", בשעה " + clock : "פעם אחת, הזמן כבר עבר");
        onceBtn.setEnabled(can);
        onceBtn.animate().cancel();
        if (animate && Motion.enabled(ctx)) onceBtn.animate().alpha(can ? 1f : 0.4f).setDuration(Motion.CONTROL).setInterpolator(Motion.FAST_OUT_SLOW_IN).start();
        else onceBtn.setAlpha(can ? 1f : 0.4f);
    }

    /** Close the panel first, then save, so the message and the new subtitle come after the motion instead of on top of it. */
    private void done(ZmanimRows.Row r, LocalDate onceDay) {
        final String key = r.key;
        final boolean after = xExact || xAfter;
        final int minutes = xExact ? 0 : xMinutes;
        openKey = null;
        justChanged = key;
        closePanel(key);
        long wait = Motion.duration(ctx, Motion.ROW_OUT);
        sheet.postDelayed(() -> reminders.create(key, after, minutes, onceDay), wait == 0 ? 0 : wait + 20); // the host saves, says so, and calls refresh()
    }

    /** The reminders changed somewhere: redraw the rows (their subtitles), keeping the scroll position. */
    public void refresh() { if (shownDay != null && sheet.isShowing(this)) build(false); }

    private View nowDivider(String hhmm) {
        LinearLayout l = new LinearLayout(ctx);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8));
        l.setContentDescription("עכשיו, " + hhmm);
        l.setFocusable(true);
        View line = new View(ctx);
        line.setBackgroundColor(Colors.ACCENT);
        l.addView(line, new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 2), 1));
        TextView t = Widgets.text(ctx, 14, Colors.ACCENT, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText("עכשיו " + hhmm);
        t.setPadding(Ui.dpi(ctx, 10), 0, 0, 0);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        l.addView(t);
        return l;
    }
}
