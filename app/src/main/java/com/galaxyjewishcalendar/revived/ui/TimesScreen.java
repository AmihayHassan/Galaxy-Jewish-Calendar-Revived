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
import com.galaxyjewishcalendar.revived.calendar.HolidayInfo;
import com.galaxyjewishcalendar.revived.calendar.Molad;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.calendar.Omer;
import com.galaxyjewishcalendar.revived.zmanim.RestTimes;
import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import com.galaxyjewishcalendar.revived.calendar.WeekPortion;
import com.galaxyjewishcalendar.revived.zmanim.MomentTimes;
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
    private final TextView subtitle, portionLine, namesLine, momentsLine, dayLine, gregLine, moladTitle, moladWhen;
    private final LinearLayout moladBox; // the molad on Shabbat Mevarchim and the day of the molad: two plain lines
    private LinearLayout omerCard; // the Omer: a row above the place card on the days of the counting; it opens the Omer card
    private FitTitle omerTitle;
    private int omerDay; // 0 outside the counting
    private LocalDate omerDate;
    private Runnable onOmer;
    private int restoreY = -1; // coming back from the Omer card: to where the list was
    private TextView placeName, lat, lon, elev;
    private LinearLayout card, details;
    private Collapsible fold; // collapsed to start with; kept while the app runs
    private final LinearLayout col;

    private Runnable onReminders;
    private java.util.function.Consumer<String> onNewReminder;

    /** The bell in the title: opens the time-of-day reminders. */
    private java.util.function.IntSupplier candleMinutes = () -> 18; // minutes before sunset, from the settings
    public void setOnReminders(Runnable r) { onReminders = r; }
    public void setOnOmer(Runnable r) { onOmer = r; }

    /** A long press on a time starts a new reminder of that time (the key is {@link ZmanimRows.Row#key}). */
    public void setCandleMinutes(java.util.function.IntSupplier m) { candleMinutes = m; }
    public void setOnNewReminder(java.util.function.Consumer<String> r) { onNewReminder = r; }

    public TimesScreen(Context c, Sheet sheet) {
        ctx = c;
        this.sheet = sheet;
        col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        subtitle = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT); // right under the title, centred and bright enough not to be skipped: it says why these times can differ from other sites
        subtitle.setText("חישוב לפי שיטת אור החיים");
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(Ui.dpi(c, 12), 0, Ui.dpi(c, 12), Ui.dpi(c, 14));
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dpi(c, 8), 0, Ui.dpi(c, 8), Ui.dpi(c, 16));
        namesLine = Widgets.text(ctx, Type.BODY, Colors.kindTint(""), Typeface.create("sans-serif-medium", Typeface.BOLD)); // the day's holiday, fast or Rosh Chodesh, as on the home card
        namesLine.setGravity(Gravity.CENTER_HORIZONTAL);
        namesLine.setPadding(0, Ui.dpi(c, 8), 0, 0); // under the Gregorian date
        momentsLine = Widgets.text(ctx, Type.TITLE, Colors.PRIMARY_TEXT, Typeface.create("sans-serif-medium", Typeface.BOLD)); // when Shabbat, a holiday or a fast starts and ends, with candles and havdalah pictures
        momentsLine.setGravity(Gravity.CENTER_HORIZONTAL);
        momentsLine.setTextDirection(View.TEXT_DIRECTION_RTL); // a picture leads its words, on the right
        momentsLine.setPadding(0, Ui.dpi(c, 4), 0, 0);
        dayLine = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        gregLine = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        dayLine.setGravity(Gravity.CENTER_HORIZONTAL); // under the centred title and the centred method line, like the day cards
        gregLine.setGravity(Gravity.CENTER_HORIZONTAL);
        portionLine = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE, Typeface.create("sans-serif-medium", Typeface.NORMAL)); // Shabbat only: the day's own portion, plain (color is kept for holidays)
        portionLine.setGravity(Gravity.CENTER_HORIZONTAL);
        portionLine.setPadding(0, Ui.dpi(c, 6), 0, 0);
        portionLine.setVisibility(View.GONE);
        head.addView(dayLine);
        head.addView(gregLine);
        head.addView(portionLine);
        head.addView(namesLine);
        head.addView(momentsLine);
        moladTitle = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.create("sans-serif-medium", Typeface.NORMAL)); // as the Gregorian line, the first one a little heavier
        moladWhen = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        moladBox = Widgets.column(c);
        for (TextView v : new TextView[] {moladTitle, moladWhen}) {
            v.setGravity(Gravity.CENTER_HORIZONTAL);
            v.setTextDirection(View.TEXT_DIRECTION_RTL);
            v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); // the box says both lines in one go
            moladBox.addView(v);
        }
        moladWhen.setPadding(0, Ui.dpi(c, 2), 0, 0);
        moladBox.setPadding(0, Ui.dpi(c, 8), 0, 0);
        moladBox.setVisibility(View.GONE);
        head.addView(moladBox);
        col.addView(head);
        col.addView(omerCard(c), cardParams(c));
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

    /** The Omer row: the wheat, the small label "ספירת העומר" over the date's own count, e.g. "20 יום לעומר". Tapping it opens the Omer card. */
    private LinearLayout omerCard(Context c) {
        omerCard = Widgets.row(c);
        omerCard.setBackground(Ui.round(c, Colors.SURFACE_CONTAINER_HIGH, 16));
        omerCard.setForeground(Ui.ripple(c, 0x00000000, 16));
        omerCard.setVisibility(View.GONE);
        omerCard.setMinimumHeight(Ui.dpi(c, 64));
        omerCard.setPadding(Ui.dpi(c, 14), Ui.dpi(c, 14), Ui.dpi(c, 14), Ui.dpi(c, 14));
        omerCard.setClickable(true);
        omerCard.setFocusable(true);
        omerCard.setOnClickListener(v -> { if (onOmer != null) onOmer.run(); });
        omerCard.addView(OmerScreen.wheat(c));
        LinearLayout omerCount = Widgets.column(c);
        omerCount.setPadding(0, 0, Ui.dpi(c, 12), 0); // right = start (the picture side): the gap goes between picture and words
        TextView label = Widgets.text(ctx, Type.SMALL, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        label.setText("ספירת העומר");
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); // the row says it
        omerTitle = new FitTitle(c); // the count in words; digits when a big font leaves no room
        omerTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, Type.HEADING);
        omerTitle.setTextColor(Colors.ON_SURFACE);
        omerTitle.setTypeface(Typeface.DEFAULT_BOLD);
        omerTitle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        omerCount.addView(label);
        omerCount.addView(omerTitle);
        omerCard.addView(omerCount, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        omerCard.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
        return omerCard;
    }

    /** The date's own count; the row is hidden outside the counting. */
    private void omer(LocalDate day) {
        omerDay = Omer.day(day);
        omerCard.setVisibility(omerDay > 0 ? View.VISIBLE : View.GONE);
        if (omerDay <= 0) return;
        omerTitle.set(Omer.titleWords(omerDay), Omer.title(omerDay));
        omerCard.setContentDescription("ספירת העומר, " + Omer.titleWords(omerDay));
    }

    /**
     * The place card. Collapsed to start with: only the row (pin, name, chevron) shows; tapping it opens the details under it (latitude,
     * longitude, elevation) and tapping again closes them. The choice is remembered while the app runs.
     */
    private LinearLayout placeCard(Context c) {
        card = Widgets.column(c);
        card.setBackground(Ui.round(c, Colors.SURFACE_CONTAINER_HIGH, 16));
        LinearLayout row = Widgets.row(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dpi(c, 64));
        row.setPadding(Ui.dpi(c, 14), Ui.dpi(c, 12), Ui.dpi(c, 14), Ui.dpi(c, 12));
        row.setForeground(Ui.ripple(c, 0x00000000, 16));
        ImageView pin = new ImageView(c);
        pin.setImageResource(R.drawable.ic_pin);
        pin.setColorFilter(Colors.ON_SURFACE); // the drawable is white: untinted it vanished on the light card
        pin.setScaleType(ImageView.ScaleType.CENTER);
        pin.setBackground(Ui.round(c, Colors.PRIMARY_CONTAINER, 10));
        pin.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(pin, new LinearLayout.LayoutParams(Ui.dpi(c, 40), Ui.dpi(c, 40)));
        placeName = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        placeName.setPadding(0, 0, Ui.dpi(c, 14), 0); // right = start (the pin side) in this always right-to-left screen: the gap goes between pin and name
        placeName.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(placeName, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1)); // wraps to two lines at a big font
        ImageView chevron = Collapsible.chevron(c);
        row.addView(chevron);
        card.addView(row);
        details = Widgets.column(c);
        details.setPadding(Ui.dpi(c, 16), 0, Ui.dpi(c, 16), Ui.dpi(c, 14));
        details.setFocusable(true); // one TalkBack stop, with the full words
        View line = new View(c);
        line.setBackgroundColor(Colors.EDGE);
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
        fold = new Collapsible(c, row, chevron, details,
                open -> "מיקום: " + placeName.getText() + (open ? ", מורחב" : ", מכווץ. הקשה מציגה קו רוחב, קו אורך וגובה"));
        return card;
    }

    /** "31.768°" without a sign (the direction letter says north/south, east/west). */
    private static String degrees(double v) { return String.format(Locale.US, "%.3f°", Math.abs(v)); }

    private TextView cell(Context c, LinearLayout into, String label, boolean divider, boolean stacked, float weight) {
        LinearLayout cell = Widgets.column(c);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView l = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        TextView v = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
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
            d.setBackgroundColor(Colors.EDGE);
            into.addView(d, new LinearLayout.LayoutParams(Ui.dpi(c, 1), LinearLayout.LayoutParams.MATCH_PARENT));
        }
        into.addView(cell, stacked ? new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                : new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)); // the two coordinates are wider: their value has a direction word
        return v;
    }

    /** The fixed title row: the same bar as every page, without its fill. */
    private View titleBar() {
        TopBar bar = TopBar.dayCard(ctx, sheet, "זמני היום");
        if (onReminders != null) { // the list of time-of-day reminders slides over this card; going back returns here
            ImageView b = Widgets.symbol(ctx, R.drawable.ic_bell, Colors.PRIMARY, 48, 32); // the same size as the close button beside it
            b.setBackground(Ui.ripple(ctx, 0x00000000, 24));
            b.setClickable(true);
            b.setContentDescription("תזכורות לזמני היום");
            b.setOnClickListener(v -> onReminders.run());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 48), Ui.dpi(ctx, 48));
            bar.addView(b, lp); // as far in from the edge as the X is at the other end
        }
        return bar;
    }

    /** Only set by debug builds (screenshots, tests): pretend it is this time of day. */
    public LocalTime fakeNow;

    private LocalDate shownDay;
    private GeoLocation shownWhere;
    private boolean shownToday, ticking;

    /** As {@link #show}, back from the Omer card: scrolled to {@code y}, and TalkBack on the row that was tapped. */
    public void showAt(LocalDate day, LocalDate hebrew, GeoLocation where, boolean isToday, int y) {
        restoreY = y;
        show(day, hebrew, where, isToday);
        restoreY = -1;
        omerCard.postDelayed(() -> omerCard.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null), Motion.duration(ctx, Motion.SHEET_OPEN));
    }

    public void show(LocalDate day, LocalDate hebrew, GeoLocation where, boolean isToday) {
        omerDate = hebrew; // the count follows the Hebrew date, a day ahead of the times' own after nightfall
        shownDay = day;
        shownWhere = where;
        shownToday = isToday;
        LinearLayout body = sheet.body();
        body.removeAllViews(); // the Omer card may be what is in it now
        if (col.getParent() != null) ((android.view.ViewGroup) col.getParent()).removeView(col);
        sheet.headerBar(titleBar());
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sp.topMargin = -Ui.dpi(ctx, 18); // up into the empty lower part of the title bar, just under the title's text
        sheet.header().addView(subtitle, sp);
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
            if (shownToday) omerDate = RestTimes.hebrewDay(Today.millis(), Today.date(), shownWhere); // the stars may have come out
            build(false);
            sheet.postDelayed(this, msToNextMinute());
        }
    };

    /** The day's starts and ends in time order, "כניסת שבת 16:22 · צאת הצום 19:01": the candles before a Shabbat or holiday starts, a havdalah candle when one ends. */
    private CharSequence momentsText(LocalDate day, GeoLocation where) {
        android.text.SpannableStringBuilder out = new android.text.SpannableStringBuilder();
        for (ShabbatLine.Moment m : ShabbatLine.day(day.getYear(), day.getMonthValue(), day.getDayOfMonth())) {
            String t = MomentTimes.time(m, day, where, candleMinutes.getAsInt());
            if (t.isEmpty()) continue;
            if (out.length() > 0) out.append("  ·  ");
            out.append(MomentIcon.trail(ctx, m, MomentIcon.lead(ctx, m, day, m.label + " " + t, Colors.PRIMARY_TEXT, 24), Colors.PRIMARY_TEXT, 24, false));
        }
        return out;
    }

    private void build(boolean scrollToNow) {
        LocalDate day = shownDay;
        GeoLocation where = shownWhere;
        boolean isToday = shownToday;
        HolidayInfo info = HolidayInfo.of(day.getYear(), day.getMonthValue(), day.getDayOfMonth());
        namesLine.setText(String.join(" · ", info.names));
        namesLine.setTextColor(Colors.kindTint(info.kind));
        namesLine.setVisibility(info.names.isEmpty() ? View.GONE : View.VISIBLE);
        CharSequence moments = momentsText(day, where);
        momentsLine.setText(moments);
        momentsLine.setVisibility(moments.length() == 0 ? View.GONE : View.VISIBLE);
        Molad.Lines molad = Molad.of(day);
        moladBox.setVisibility(molad == null ? View.GONE : View.VISIBLE);
        if (molad != null) {
            moladTitle.setText(molad.title);
            moladWhen.setText(molad.when);
            moladBox.setContentDescription(molad.spoken);
        }
        dayLine.setText(MonthModel.dayName(day) + " · " + MonthModel.hebrewFull(day));
        gregLine.setText(MonthModel.gregorianFull(day));
        String portion = day.getDayOfWeek() == java.time.DayOfWeek.SATURDAY ? WeekPortion.of(day) : null; // null on a festival Shabbat: the holiday line says it
        portionLine.setText(portion == null ? "" : "פרשת " + portion);
        portionLine.setVisibility(portion == null ? View.GONE : View.VISIBLE);
        placeName.setText(where.getLocationName());
        double la = where.getLatitude(), lo = where.getLongitude();
        String laDir = la >= 0 ? "צפון" : "דרום", loDir = lo >= 0 ? "מזרח" : "מערב"; // a word, never a minus sign
        lat.setText(degrees(la) + " " + (la >= 0 ? "צ׳" : "ד׳")); // abbreviations only (no room for words); no-break space so the letter never wraps alone
        lon.setText(degrees(lo) + " " + (lo >= 0 ? "מז׳" : "מע׳"));
        long el = Math.round(where.getElevation());
        elev.setText(el + " מ׳"); // metres, short (the user's call; the experts preferred "מטר")
        fold.describe();
        details.setContentDescription(String.format(Locale.US, "קו רוחב %.3f מעלות %s, קו אורך %.3f מעלות %s, גובה מעל פני הים %d מטרים",
                Math.abs(la), laDir, Math.abs(lo), loDir, el));

        list.removeAllViews();
        List<ZmanimRows.Row> rows = ZmanimRows.of(day, where);
        LocalTime now = fakeNow != null ? fakeNow : Today.time();
        int nowMin = now.getHour() * 60 + now.getMinute();
        omer(omerDate);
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
                TextView s = Widgets.text(ctx, Type.BODY, Colors.PRIMARY, Typeface.create("sans-serif-medium", Typeface.BOLD));
                s.setText(r.section);
                Ui.heading(s);
                s.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 14), Ui.dpi(ctx, 8), Ui.dpi(ctx, 4));
                list.addView(s);
            }
            list.addView(row(r, isToday && r.minutes != -1 && eff(r) <= nowMin, seen));
        }
        if (isToday && !placed) { nowView = nowDivider(hhmm); list.addView(nowView); } // after every row (the last one has no time)
        if (!scrollToNow) return;
        int back = restoreY;
        if (back >= 0 || isToday && nowView != null) {
            final View target = nowView;
            col.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() { // once the rows have their places
                @Override public void onGlobalLayout() {
                    col.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    sheet.scrollBodyTo(back >= 0 ? back : Math.max(0, list.getTop() + target.getTop() - Ui.dpi(ctx, 160))); // instant, never smooth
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
        outer.setBackground(Ui.round(ctx, Colors.phaseTint(r.kind), 12));
        outer.setAlpha(past ? 0.85f : 1f); // past rows are only slightly dimmer (weak eyesight)
        outer.setFocusable(true);
        outer.setContentDescription(said);
        if (onNewReminder != null) outer.setOnLongClickListener(v -> { // hold a time to set a reminder for it
            v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            onNewReminder.accept(r.key);
            return true;
        });

        View dotView = new View(ctx);
        dotView.setBackground(Ui.round(ctx, Colors.phaseAccent(r.kind), 5));
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 10), Ui.dpi(ctx, 10));
        dp.setMarginEnd(Ui.dpi(ctx, 14));
        row.addView(dotView, dp);

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        boolean key = r.kind.equals("sun") || r.kind.equals("mid") || r.kind.equals("set");
        TextView name = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE, Typeface.create("sans-serif-medium", key ? Typeface.BOLD : Typeface.NORMAL));
        name.setText(r.name);
        texts.addView(name);
        if (!r.sub.isEmpty()) {
            TextView sub = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
            sub.setText(r.sub);
            texts.addView(sub);
        }
        LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        wide.setMarginEnd(Ui.dpi(ctx, 8)); // a long line never runs into the time
        row.addView(texts, wide);

        TextView time = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.create("sans-serif-medium", key ? Typeface.BOLD : Typeface.NORMAL));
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
        TextView label = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        label.setText(seen.sub);
        l.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView time = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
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
        line.setBackgroundColor(Colors.PRIMARY);
        l.addView(line, new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 2), 1));
        TextView t = Widgets.text(ctx, Type.BODY, Colors.PRIMARY, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText("עכשיו " + hhmm);
        t.setPadding(Ui.dpi(ctx, 10), 0, 0, 0);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        l.addView(t);
        return l;
    }
}
