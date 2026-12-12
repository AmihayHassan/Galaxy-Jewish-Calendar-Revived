package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.zmanim.ZmanimRows;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

/** "Times of day" card: one day, Or HaChaim only, under a box with the week's portion, the Omer count and the coming molad. Key moments have a muted tint and a dot; today has a "now" divider that moves with the clock. Lives in a {@link Sheet}. */
public final class TimesScreen {
    private final Context ctx;
    private final Sheet sheet;
    private final LinearLayout list;
    private final TextView dayLine, gregLine;
    private TextView placeName, lat, lon, elev;
    private LinearLayout card, row, details, dayInfo;
    private ImageView chevron;
    private boolean expanded; // collapsed to start with; kept while the app runs
    private final LinearLayout col;

    private Runnable onReminders;
    private java.util.function.Consumer<String> onNewReminder;

    /** The bell in the title: opens the time-of-day reminders. */
    public void setOnReminders(Runnable r) { onReminders = r; }

    /** A long press on a time starts a new reminder of that time (the key is {@link ZmanimRows.Row#key}). */
    public void setOnNewReminder(java.util.function.Consumer<String> r) { onNewReminder = r; }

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
        dayInfo = Widgets.column(c); // the week's portion, the Omer and the molad: filled in build()
        dayInfo.setBackground(Ui.round(c, Colors.BAR, 16));
        dayInfo.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 4), Ui.dpi(c, 16), Ui.dpi(c, 12));
        col.addView(dayInfo, cardParams(c));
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

    /** One line of the day box: its name small above, the words below; one TalkBack stop for both. */
    private View infoLine(com.galaxyjewishcalendar.revived.calendar.DayDetails.Line l) {
        LinearLayout r = Widgets.column(ctx);
        r.setPadding(0, Ui.dpi(ctx, 8), 0, 0);
        r.setFocusable(true);
        r.setContentDescription(l.label + ": " + l.text);
        TextView a = Widgets.text(ctx, 14, Colors.ACCENT, Widgets.bold());
        a.setText(l.label);
        a.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        r.addView(a);
        TextView b = Widgets.text(ctx, 17, Colors.WHITE, Typeface.DEFAULT);
        b.setText(l.text);
        b.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        r.addView(b);
        return r;
    }

    /** The fixed title row: the same bar as every page, without its fill. */
    private View titleBar() {
        TopBar bar = new TopBar(ctx, R.drawable.ic_close, "סגירה", sheet::dismiss, false);
        bar.setTitle("זמני היום");
        bar.setLayoutParams(TopBar.size(ctx));
        if (onReminders != null) { // the list of time-of-day reminders slides over this card; going back returns here
            ImageView b = new ImageView(ctx);
            b.setImageResource(R.drawable.ic_bell);
            b.setColorFilter(Colors.ACCENT);
            b.setScaleType(ImageView.ScaleType.CENTER);
            b.setBackground(Ui.ripple(ctx, 0x00000000, 24));
            b.setClickable(true);
            b.setContentDescription("תזכורות לזמני היום");
            b.setOnClickListener(v -> onReminders.run());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 48), Ui.dpi(ctx, 48));
            lp.setMarginEnd(Ui.dpi(ctx, 12));
            bar.addView(b, lp);
        }
        return bar;
    }

    private static int tint(String kind) {
        switch (kind) {
            case "sun": return 0x21F5B93A;
            case "mid": return 0x2195D2EB;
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
            case "mid": return 0xFF95D2EB;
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
        dayInfo.removeAllViews();
        for (com.galaxyjewishcalendar.revived.calendar.DayDetails.Line l : com.galaxyjewishcalendar.revived.calendar.DayDetails.of(day)) dayInfo.addView(infoLine(l));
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
        List<ZmanimRows.Row> rows = ZmanimRows.of(day, where);
        LocalTime now = fakeNow != null ? fakeNow : Today.time();
        int nowMin = now.getHour() * 60 + now.getMinute();
        String hhmm = String.format(Locale.US, "%02d:%02d", now.getHour(), now.getMinute());
        boolean placed = false;
        View nowView = null;
        for (int i = 0; i < rows.size(); i++) {
            ZmanimRows.Row r = rows.get(i);
            ZmanimRows.Row seen = i + 1 < rows.size() && rows.get(i + 1).key.endsWith(ZmanimRows.VISIBLE) ? rows.get(++i) : null; // drawn inside r's card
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
            list.addView(row(r, isToday && r.minutes != -1 && eff(r) <= nowMin, seen));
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

    /** One time. {@code seen} (or null) is the same moment seen from the place's elevation: a small line inside the same card. */
    private View row(ZmanimRows.Row r, boolean past, ZmanimRows.Row seen) {
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dpi(ctx, 56));
        row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 8), Ui.dpi(ctx, 16), Ui.dpi(ctx, 8));
        String said = r.name + (r.sub.isEmpty() ? "" : ", " + r.sub) + ", " + r.time;
        LinearLayout card = null;
        if (seen != null) {
            card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            said += ". " + seen.sub + ", " + seen.time; // one stop for TalkBack, both times
        }
        View outer = card != null ? card : row;
        outer.setBackground(Ui.round(ctx, tint(r.kind), 12));
        outer.setAlpha(past ? 0.85f : 1f); // past rows are only slightly dimmer (weak eyesight)
        outer.setFocusable(true);
        outer.setContentDescription(said);
        if (onNewReminder != null) outer.setOnLongClickListener(v -> { // hold a time to set a reminder for it
            v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            onNewReminder.accept(r.key);
            return true;
        });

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
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView time = Widgets.text(ctx, 20, Colors.WHITE, Typeface.create("sans-serif-medium", key ? Typeface.BOLD : Typeface.NORMAL));
        time.setText(r.time);
        time.setTextDirection(View.TEXT_DIRECTION_LTR);
        time.setFontFeatureSettings("tnum");
        row.addView(time);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dpi(ctx, 3);
        outer.setLayoutParams(lp);
        if (card != null) {
            card.addView(row);
            card.addView(seenLine(seen));
        }
        return outer;
    }

    /** The small second line of a card: the time seen from the place's elevation, level with the name above it. */
    private View seenLine(ZmanimRows.Row seen) {
        LinearLayout l = new LinearLayout(ctx);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(Ui.dpi(ctx, 16), 0, Ui.dpi(ctx, 16), Ui.dpi(ctx, 10));
        l.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        l.addView(new View(ctx), new LinearLayout.LayoutParams(Ui.dpi(ctx, 24), 1)); // the dot's width and gap, so the text lines up with the name
        TextView label = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        label.setText(seen.sub);
        l.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView time = Widgets.text(ctx, 16, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        time.setText(seen.time);
        time.setTextDirection(View.TEXT_DIRECTION_LTR);
        time.setFontFeatureSettings("tnum");
        l.addView(time);
        return l;
    }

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
