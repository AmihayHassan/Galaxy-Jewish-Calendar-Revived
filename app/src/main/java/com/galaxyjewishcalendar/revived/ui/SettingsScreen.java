package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ImageView;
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

/**
 * Settings: calendar display, holiday names, candle lighting minutes. Changes apply at once. Options that cannot work on a
 * small screen are hidden with a short caption in their place (the saved choice is never overwritten).
 */
public final class SettingsScreen extends LinearLayout {
    private final Context ctx;
    private final Prefs prefs;
    private final LinearLayout column;
    private Runnable onBack, onChange, onReminders;
    private java.util.function.Supplier<String> remindersSummary = () -> "";
    private int tier = Tier.A;
    private MonthModel.Mode mode = MonthModel.Mode.HEBREW;
    private GeoLocation place;
    private LocalDate selected = Today.date();
    private LocalDate previewDay = selected; // the day marked as selected in the preview (it only lives in the preview)
    // what each switch and option showed before the last rebuild: a rebuilt control starts from that and eases to its new state
    private final java.util.Map<String, Boolean> shown = new java.util.HashMap<>();
    private LinearLayout previewStrip;

    public SettingsScreen(Context c, Prefs prefs) {
        super(c);
        ctx = c;
        this.prefs = prefs;
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.BG);

        TopBar bar = new TopBar(c, R.drawable.ic_chev_right, "חזרה", () -> { if (onBack != null) onBack.run(); }, true);
        bar.setTitle("הגדרות");
        addView(bar, TopBar.size(c));

        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        column = new LinearLayout(c);
        column.setOrientation(VERTICAL);
        column.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 32));
        scroll.addView(column, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
    }

    public void setOnBack(Runnable r) { onBack = r; }

    public void setOnChange(Runnable r) { onChange = r; }

    /** Draw again (something shown here changed elsewhere, like the reminders summary). */
    public void rebuild() { build(); }

    /** The row that opens the time-of-day reminders; {@code summary} is its second line (read each time the screen is built). */
    public void setReminders(Runnable open, java.util.function.Supplier<String> summary) { onReminders = open; remindersSummary = summary; }

    /** Rebuild for the current screen tier and calendar mode (the other-date switch names the other calendar). */
    public void show(int tier, MonthModel.Mode mode, GeoLocation place, LocalDate selected) {
        this.selected = selected;
        this.previewDay = selected;
        this.tier = tier;
        this.mode = mode;
        this.place = place;
        shown.clear(); // opening the screen never animates
        build();
    }

    private void changed() {
        android.graphics.Bitmap old = previewStrip == null ? null : Motion.snapshot(previewStrip); // the preview cross-fades to its new look
        if (onChange != null) onChange.run();
        build();
        // The old picture fades out over the new, fully drawn week: what did not change is the same colour under and over it, so it
        // stays steady; only what changed fades (fading the new week in as well made everything dip halfway).
        if (old != null) Motion.ghost(previewStrip, old, 0, Motion.PREVIEW, true, null);
    }

    private void heading(String s) {
        TextView t = Widgets.text(ctx, 14, Colors.ACCENT, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText(s);
        Ui.heading(t);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dpi(ctx, 4), Ui.dpi(ctx, 16), Ui.dpi(ctx, 4), Ui.dpi(ctx, 8));
        column.addView(t, lp);
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(VERTICAL);
        l.setBackground(Ui.round(ctx, Colors.CARD, 16));
        column.addView(l, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return l;
    }

    /** A real week of day cells drawn with the current choices, so every change shows at once. */
    private void preview() {
        heading("תצוגה מקדימה");
        LinearLayout card = card();
        MonthModel model = MonthModel.build(mode, MonthModel.monthStart(mode, previewDay), previewDay, Today.date());
        int row = 0; // the week of the day shown as selected
        for (int i = 0; i < model.cells.size(); i++) if (model.cells.get(i).date.equals(previewDay)) row = i / 7;
        CellStyle style = new CellStyle(tier, prefs.showOtherDate(), prefs.holidayStyle(), Tier.nudgeDp(76f));
        LinearLayout strip = new LinearLayout(ctx);
        strip.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8));
        float maxWidth = (ctx.getResources().getDisplayMetrics().widthPixels - Ui.dpi(ctx, 24 + 16 + 18)) / 7f - Ui.dpi(ctx, 2);
        boolean two = false;
        CellView[] views = new CellView[7];
        for (int c = 0; c < 7; c++) {
            views[c] = new CellView(ctx);
            views[c].setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            MonthModel.Cell cell = model.cells.get(row * 7 + c);
            if (!cell.label.isEmpty() && views[c].measureLabel(cell.label) > maxWidth) two = true;
        }
        for (int c = 0; c < 7; c++) {
            MonthModel.Cell shown = model.cells.get(row * 7 + c);
            views[c].bind(shown, style, two);
            views[c].setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            views[c].setClickable(true);
            views[c].setOnClickListener(v -> { previewDay = shown.date; build(); }); // see how this day looks when it is selected
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 76), 1);
            lp.setMargins(Ui.dpi(ctx, 1.5f), 0, Ui.dpi(ctx, 1.5f), 0);
            strip.addView(views[c], lp); // first child is Sunday, at the right
        }
        previewStrip = strip;
        strip.setContentDescription("תצוגה מקדימה של שבוע בלוח לפי ההגדרות");
        strip.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        card.addView(strip);
        // the explanation on the right, the "today" button on the left, side by side
        LinearLayout foot = new LinearLayout(ctx);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.setPadding(Ui.dpi(ctx, 16), 0, Ui.dpi(ctx, 16), Ui.dpi(ctx, 8)); // left: the button keeps off the card edge
        TextView cap = caption("כך ייראה השבוע, לפי ההגדרות שלמטה. לחצו על יום כדי לראות איך הוא נראה כשהוא נבחר");
        foot.addView(cap, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        TextView today = Widgets.outline(ctx, "היום", Colors.WHITE, 44);
        today.setContentDescription("הצג את היום הנוכחי בתצוגה המקדימה");
        today.setOnClickListener(v -> { previewDay = Today.date(); build(); });
        today.setPadding(Ui.dpi(ctx, 24), 0, Ui.dpi(ctx, 24), 0);
        foot.addView(today, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, Ui.dpi(ctx, 44)));
        card.addView(foot);
    }

    /** The coming Friday's candle time with the minutes chosen below. */
    private View candleLine() {
        LocalDate f = Today.date();
        while (f.getDayOfWeek() != DayOfWeek.FRIDAY) f = f.plusDays(1);
        ShabbatLine.Moment mo = ShabbatLine.of(f.getYear(), f.getMonthValue(), f.getDayOfMonth());
        String time = mo == null || place == null ? "" : MomentTimes.time(mo, f, place, prefs.candleMinutes());
        if (time.isEmpty()) return new View(ctx);
        TextView t = Widgets.text(ctx, 16, Colors.LINE, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText("בשישי הקרוב (" + f.getDayOfMonth() + "/" + f.getMonthValue() + "): " + mo.label + " ‎" + time);
        t.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 2), Ui.dpi(ctx, 16), Ui.dpi(ctx, 10));
        return t;
    }

    private void build() {
        boolean opening = shown.isEmpty(); // the first build after show() has nothing to ease from
        column.removeAllViews();
        preview();
        heading("תצוגת הלוח");
        LinearLayout card = card();

        if (tier != Tier.D) {
            String other = mode == MonthModel.Mode.HEBREW ? "הצג גם את התאריך הלועזי" : "הצג גם את התאריך העברי";
            card.addView(switchRow("other", other, "מופיע בקטן בתוך כל יום", prefs.showOtherDate(), v -> {
                prefs.setShowOtherDate(!prefs.showOtherDate());
                changed();
            }));
        } else {
            card.addView(caption("במסך בגודל הזה לא נכנסים התאריך הנוסף ושמות החגים. אפשר להשתמש בנקודה או להסתיר."));
        }

        card.addView(Widgets.divider(ctx));
        LinearLayout hol = group(card, "שמות חגים בלוח", null);
        String style = prefs.holidayStyle();
        boolean small = tier == Tier.C || tier == Tier.D;
        if (small && style.equals(Prefs.HOL_NAME)) style = Prefs.HOL_DOT; // shown as "dot" here; the saved choice stays "name"
        hol.addView(radio("hol:none", "לא להציג", "את שם החג תראה למטה כשתלחץ על היום", style.equals(Prefs.HOL_NONE), () -> { prefs.setHolidayStyle(Prefs.HOL_NONE); changed(); }));
        hol.addView(radio("hol:dot", "נקודה", "נקודה קטנה בתוך היום. את השם תראה למטה", style.equals(Prefs.HOL_DOT), () -> { prefs.setHolidayStyle(Prefs.HOL_DOT); changed(); }));
        if (!small) hol.addView(radio("hol:name", "שם החג", "השם כתוב בתוך היום", style.equals(Prefs.HOL_NAME), () -> { prefs.setHolidayStyle(Prefs.HOL_NAME); changed(); }));
        else if (tier == Tier.C) hol.addView(caption("שמות מלאים של חגים לא נכנסים במסך בגודל הזה, ולכן מוצגת נקודה."));

        card.addView(Widgets.divider(ctx));
        LinearLayout candle = group(card, "הדלקת נרות בערב שבת", "כמה דקות לפני השקיעה");
        candle.addView(candleLine());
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
        if (custom) {
            View st = stepper(cur);
            Boolean was = shown.put("stepper", true);
            if (was == null && !opening && Motion.enabled(ctx)) { // the stepper unfolds when "custom" is picked
                st.setAlpha(0f);
                st.setTranslationY(-Ui.dp(ctx, 10));
                st.animate().alpha(1f).translationY(0f).setDuration(Motion.CONTROL).setInterpolator(Motion.FAST_OUT_SLOW_IN).start();
            }
            candle.addView(st);
        } else shown.remove("stepper");
        heading("תזכורות");
        LinearLayout reminders = card();
        reminders.addView(remindersRow());
        column.addView(versionLine());
    }

    /** The installed version, small and quiet at the very bottom: it tells which build is running, for bug reports. */
    private View remindersRow() {
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dpi(ctx, 72));
        row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 10), Ui.dpi(ctx, 16), Ui.dpi(ctx, 10));
        row.setBackground(Ui.ripple(ctx, 0x00000000, 16));
        row.setClickable(true);
        row.setOnClickListener(v -> { if (onReminders != null) onReminders.run(); });
        row.addView(Widgets.icon(ctx, R.drawable.ic_bell, Colors.ACCENT, 24));
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(VERTICAL);
        texts.setPadding(0, 0, Ui.dpi(ctx, 12), 0);
        TextView t = Widgets.text(ctx, 17, Colors.WHITE, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText("תזכורות לזמני היום");
        TextView h = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        h.setText(remindersSummary.get());
        texts.addView(t);
        texts.addView(h);
        row.addView(texts, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        row.addView(Widgets.icon(ctx, R.drawable.ic_chev_left, Colors.DISABLED_TEXT, 28));
        row.setContentDescription("תזכורות לזמני היום, " + remindersSummary.get());
        return row;
    }

    private TextView versionLine() {
        String v = "?";
        try { v = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException ignored) { /* shows "?" */ }
        TextView t = Widgets.text(ctx, 14, Colors.MUTED, Typeface.DEFAULT);
        // the number is its own left-to-right run, so "0.2.2-beta" keeps its order in the right-to-left line
        t.setText("גרסה " + android.text.BidiFormatter.getInstance(true).unicodeWrap(v, android.text.TextDirectionHeuristics.LTR));
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 16), Ui.dpi(ctx, 16), Ui.dpi(ctx, 12));
        return t;
    }

    private LinearLayout group(LinearLayout parent, String title, String subtitle) {
        LinearLayout g = new LinearLayout(ctx);
        g.setOrientation(VERTICAL);
        TextView t = Widgets.text(ctx, 17, Colors.WHITE, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText(title);
        Ui.heading(t);
        t.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 14), Ui.dpi(ctx, 16), Ui.dpi(ctx, subtitle == null ? 2 : 0));
        g.addView(t);
        if (subtitle != null) {
            TextView s = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
            s.setText(subtitle);
            s.setPadding(Ui.dpi(ctx, 16), 0, Ui.dpi(ctx, 16), Ui.dpi(ctx, 4));
            g.addView(s);
        }
        parent.addView(g, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return g;
    }

    private TextView caption(String s) {
        TextView t = Widgets.text(ctx, 14, Colors.MUTED, Typeface.DEFAULT);
        t.setText(s);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 8), Ui.dpi(ctx, 16), Ui.dpi(ctx, 14));
        return t;
    }

    /** Row with title, help text, the words on/off and the switch. The whole row is one TalkBack switch. */
    private View switchRow(String key, String title, String help, boolean on, OnClickListener l) {
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dpi(ctx, 72));
        row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 10), Ui.dpi(ctx, 16), Ui.dpi(ctx, 10));
        row.setBackground(Ui.ripple(ctx, 0x00000000, 16));
        row.setClickable(true);
        row.setOnClickListener(l);
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(VERTICAL);
        TextView t = Widgets.text(ctx, 17, Colors.WHITE, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText(title);
        TextView h = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        h.setText(help);
        texts.addView(t);
        texts.addView(h);
        row.addView(texts, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        TextView word = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.create("sans-serif-medium", Typeface.BOLD));
        word.setText(on ? "פעיל" : "כבוי");
        word.setPadding(Ui.dpi(ctx, 8), 0, Ui.dpi(ctx, 10), 0);
        row.addView(word);
        SwitchView sv = new SwitchView(ctx);
        Boolean was = shown.put(key, on);
        sv.setOn(was == null ? on : was, false);
        if (was != null && was != on) sv.setOn(on, true); // eases from what the previous build showed
        int onColor = Colors.WHITE, offColor = Colors.DISABLED_TEXT;
        sv.setOnAmt(a -> word.setTextColor(AmtView.mix(offColor, onColor, a)));
        word.setTextColor(AmtView.mix(offColor, onColor, sv.amt));
        row.addView(sv);
        row.setContentDescription(title + ", " + help);
        row.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Switch");
                info.setCheckable(true);
                info.setChecked(on);
                info.setText(title + ", " + help + ", " + (on ? "פעיל" : "כבוי"));
            }
        });
        return row;
    }

    /** Radio row: title, help text and a 24 dp circle; selected = bold title, filled ring with a check. */
    private View radio(String key, String title, String help, boolean sel, Runnable pick) {
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dpi(ctx, 64));
        row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 10), Ui.dpi(ctx, 16), Ui.dpi(ctx, 10));
        row.setBackground(Ui.ripple(ctx, 0x00000000, 0));
        row.setClickable(true);
        row.setOnClickListener(v -> pick.run());
        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(VERTICAL);
        TextView t = Widgets.text(ctx, 16, Colors.WHITE, Typeface.create("sans-serif-medium", sel ? Typeface.BOLD : Typeface.NORMAL));
        t.setText(title);
        TextView h = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        h.setText(help);
        h.setLineSpacing(0, 1.1f);
        texts.addView(t);
        texts.addView(h);
        row.addView(texts, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        RadioMark ring = new RadioMark(ctx, 0xFF0D0F14);
        Boolean was = shown.put(key, sel);
        ring.setOn(was == null ? sel : was, false);
        if (was != null && was != sel) ring.setOn(sel, true); // the ring fills and the check draws in
        row.addView(ring);
        row.setContentDescription(title + ", " + help);
        row.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.RadioButton");
                info.setCheckable(true);
                info.setChecked(sel);
            }
        });
        return row;
    }

    /** -5, -1, number, +1, +5 (the same look as the date picker's quick jump). */
    private View stepper(int value) {
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 4), Ui.dpi(ctx, 16), Ui.dpi(ctx, 16));
        row.addView(stepButton("−5", "הפחת 5 דקות", value - 5));
        row.addView(stepButton("−1", "הפחת דקה", value - 1));
        TextView num = Widgets.text(ctx, 24, Colors.WHITE, Typeface.DEFAULT_BOLD);
        num.setText(value + " דק׳");
        num.setGravity(Gravity.CENTER);
        num.setBackground(Ui.round(ctx, Colors.BG, 28));
        num.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(Ui.dpi(ctx, 112), Ui.dpi(ctx, 56));
        np.setMargins(Ui.dpi(ctx, 4), 0, Ui.dpi(ctx, 4), 0);
        row.addView(num, np);
        row.addView(stepButton("+1", "הוסף דקה", value + 1));
        row.addView(stepButton("+5", "הוסף 5 דקות", value + 5));
        return row;
    }

    private View stepButton(String label, String description, int target) {
        TextView b = Widgets.text(ctx, 16, Colors.WHITE, Typeface.DEFAULT_BOLD);
        b.setText(label);
        b.setTextDirection(View.TEXT_DIRECTION_LTR);
        b.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable g = Ui.round(ctx, 0x00000000, 24);
        g.setStroke(Ui.dpi(ctx, 1), 0xFF3D424D);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), g, Ui.round(ctx, Colors.WHITE, 24)));
        b.setContentDescription(description);
        b.setClickable(true);
        b.setOnClickListener(v -> { prefs.setCandle(Prefs.clampCandle(target), true); changed(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 48), 1);
        lp.setMargins(Ui.dpi(ctx, 2), 0, Ui.dpi(ctx, 2), 0);
        b.setLayoutParams(lp);
        return b;
    }
}
