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

    /** What the bells of the card do: the list of reminders, a new one for one time, and which times already have one. */
    public interface Reminders {
        void openList();
        void newFor(String key);
        java.util.Set<String> keysWithReminders();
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
        if (reminders != null) bar.addView(bell(true, "תזכורות לזמני היום", () -> { sheet.dismiss(); reminders.openList(); }), new LinearLayout.LayoutParams(Ui.dpi(ctx, 48), Ui.dpi(ctx, 48)));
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

    private View row(ZmanimRows.Row r, boolean past) {
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dpi(ctx, 56));
        row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 8), Ui.dpi(ctx, 16), Ui.dpi(ctx, 8));
        row.setBackground(Ui.round(ctx, tint(r.kind), 12));
        row.setAlpha(past ? 0.85f : 1f); // past rows are only slightly dimmer (weak eyesight)
        row.setFocusable(true);
        row.setContentDescription(r.name + (r.sub.isEmpty() ? "" : ", " + r.sub) + ", " + r.time);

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
        if (reminders != null) {
            boolean has = reminders.keysWithReminders().contains(r.key);
            String what = r.name + (r.key.endsWith("Mga") || r.key.endsWith("Gra") ? ", " + r.sub : "");
            row.addView(bell(has, has ? "יש תזכורת ל" + what + ", לחצו לרשימת התזכורות" : "תזכורת ל" + what,
                    () -> { sheet.dismiss(); if (has) reminders.openList(); else reminders.newFor(r.key); }), new LinearLayout.LayoutParams(Ui.dpi(ctx, 48), Ui.dpi(ctx, 48)));
        }

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dpi(ctx, 3);
        row.setLayoutParams(lp);
        return row;
    }

    /** A round 48 dp bell button; bright when {@code lit}. */
    private View bell(boolean lit, String description, Runnable click) {
        ImageView b = new ImageView(ctx);
        b.setImageResource(R.drawable.ic_bell);
        b.setColorFilter(lit ? Colors.ACCENT : Colors.DISABLED_TEXT);
        b.setScaleType(ImageView.ScaleType.CENTER);
        b.setBackground(Ui.ripple(ctx, 0x00000000, 24));
        b.setClickable(true);
        b.setContentDescription(description);
        b.setOnClickListener(v -> click.run());
        return b;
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
