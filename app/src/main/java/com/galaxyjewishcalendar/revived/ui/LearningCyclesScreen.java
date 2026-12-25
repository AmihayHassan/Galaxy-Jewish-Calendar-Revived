package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextSwitcher;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.calendar.DailyLearning;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The page where the daily-learning cycles are chosen: one collapsed card per kind of study (Gemara, Mishna, ...). A card names what is
 * inside and shows, in a blue badge, how many of its cycles are on; opening it lists them as the app's usual switches. Nothing is kept
 * until "שמירה": the switches change a draft, and leaving with a changed draft asks first. Built once: the switches change in place
 * and a card stays open while the app runs.
 */
public final class LearningCyclesScreen extends LinearLayout {
    private static final String HINT = "בחרו אילו מסלולים יופיעו בלימוד היומי";
    private static final String NONE = "לא נבחר אף מסלול, כרטיס הלימוד יהיה ריק";

    private final Context ctx;
    private final Prefs prefs;
    private final TextSwitcher caption;
    private final TextView clear;
    private final List<Section> sections = new ArrayList<>();
    private Set<String> shown = new HashSet<>(); // the draft: ids of the cycles that are on
    private Runnable onClose;
    private Consumer<Runnable> onDiscard;

    public LearningCyclesScreen(Context c, Prefs prefs) {
        super(c);
        ctx = c;
        this.prefs = prefs;
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.SURFACE);
        TopBar bar = new TopBar(c, R.drawable.ic_close, "סגירה", this::requestLeave, true);
        bar.setTitle("מסלולי לימוד");
        addView(bar, TopBar.size(c));
        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout column = Widgets.column(c);
        column.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 4), Ui.dpi(c, 16), Ui.dpi(c, 16));
        scroll.addView(column, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        caption = new TextSwitcher(c); // the hint and the "nothing chosen" line cross-fade
        caption.setFactory(() -> {
            TextView t = Widgets.text(c, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
            t.setLineSpacing(0, 1.15f);
            t.setPadding(Ui.dpi(c, 4), Ui.dpi(c, 4), Ui.dpi(c, 4), Ui.dpi(c, 16));
            return t;
        });
        column.addView(caption);
        for (DailyLearning.Group g : DailyLearning.Group.values()) {
            Section s = new Section(g);
            sections.add(s);
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dpi(c, 12);
            column.addView(s.card, lp);
        }
        clear = Widgets.outline(c, "ניקוי כל המסלולים", Colors.ON_SURFACE, 56);
        clear.setOnClickListener(v -> {
            for (Section s : sections) s.setAll(false);
            refresh(true);
            clear.announceForAccessibility("כל המסלולים כובו");
        });
        LayoutParams cp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cp.topMargin = Ui.dpi(c, 4);
        column.addView(clear, cp);
        LinearLayout foot = Widgets.column(c);
        foot.setBackgroundColor(Colors.SURFACE);
        foot.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 12), Ui.dpi(c, 16), Ui.dpi(c, 20));
        TextView save = Widgets.primary(c, "שמירה", 56);
        save.setTextSize(Type.TITLE);
        save.setOnClickListener(v -> {
            prefs.setLearningShown(shown);
            if (onClose != null) onClose.run();
        });
        foot.addView(save, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        addView(foot, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        load();
    }

    /** The page was closed (after "שמירה", or once leaving was confirmed). */
    public void setOnClose(Runnable r) { onClose = r; }

    /** The draft has changes: the host asks, and runs the given step only if the user confirms leaving. */
    public void setOnDiscard(Consumer<Runnable> ask) { onDiscard = ask; }

    /** The X or the back key. */
    public void requestLeave() {
        if (shown.equals(prefs.learningShown()) || onDiscard == null) { if (onClose != null) onClose.run(); }
        else onDiscard.accept(onClose);
    }

    /** Starts a visit: the draft is what is saved, and every switch shows it. */
    public void load() {
        shown = new HashSet<>(prefs.learningShown());
        for (Section s : sections) s.show();
        refresh(false);
    }

    private boolean on(DailyLearning.Cycle c) { return shown.contains(c.id); }

    private void put(DailyLearning.Cycle c, boolean on) { if (on) shown.add(c.id); else shown.remove(c.id); }

    private void refresh(boolean animate) {
        int total = 0;
        for (Section s : sections) total += s.count();
        String line = total == 0 ? NONE : HINT;
        int tint = total > 0 ? Colors.ON_SURFACE : Colors.ON_SURFACE_DIM;
        if (animate) { Motion.swap(caption, line); Motion.tint(clear, tint); } else { caption.setCurrentText(line); clear.setTextColor(tint); }
        clear.setEnabled(total > 0);
        for (Section s : sections) s.refresh(animate);
    }

    /** One kind of study: its header (name, what is inside, badge, chevron) and the switches under it. */
    private final class Section {
        final DailyLearning.Group group;
        final LinearLayout card = Widgets.card(ctx, 16);
        final SlideLabel badge;
        private int shownCount;
        final Collapsible fold;
        private boolean badgeShown;
        private final List<DailyLearning.Cycle> cyclesOf;
        private final List<SwitchRow> switches = new ArrayList<>();
        private final TextView all;

        Section(DailyLearning.Group group) {
            this.group = group;
            LinearLayout row = Widgets.row(ctx);
            row.setMinimumHeight(Ui.dpi(ctx, 72));
            row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 12), Ui.dpi(ctx, 16), Ui.dpi(ctx, 12));
            row.setForeground(Ui.ripple(ctx, 0x00000000, 16));
            LinearLayout texts = Widgets.column(ctx);
            TextView title = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE, Widgets.bold());
            title.setText(group.label);
            texts.addView(title);
            TextView contents = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
            contents.setText(group.contents);
            texts.addView(contents);
            texts.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(texts, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
            badge = new SlideLabel(ctx, Type.BODY, Colors.ON_PRIMARY).vertical().wrapping(); // the number rolls up or down, and the badge glides to its new width
            badge.setMinimumWidth(Ui.dpi(ctx, 24));
            badge.setMinimumHeight(Ui.dpi(ctx, 24));
            badge.setPadding(Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 6), 0);
            badge.setBackground(Ui.round(ctx, Colors.PRIMARY, 12));
            badge.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            LayoutParams bp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            bp.setMarginStart(Ui.dpi(ctx, 8));
            bp.setMarginEnd(Ui.dpi(ctx, 8));
            row.addView(badge, bp);
            ImageView chevron = Collapsible.chevron(ctx);
            row.addView(chevron);
            card.addView(row);
            LinearLayout details = Widgets.column(ctx);
            details.addView(Widgets.divider(ctx, Colors.EDGE));
            cyclesOf = group.cycles();
            for (DailyLearning.Cycle c : cyclesOf) details.addView(cycleRow(c));
            details.addView(Widgets.divider(ctx, Colors.EDGE));
            all = allRow();
            details.addView(all, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            card.addView(details, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
            fold = new Collapsible(ctx, row, chevron, details,
                    open -> group.label + ", " + group.contents + ", " + count() + " מתוך " + cyclesOf.size() + " פעילים" + (open ? ", מורחב" : ", מכווץ"));
        }

        int count() {
            int n = 0;
            for (DailyLearning.Cycle c : cyclesOf) if (on(c)) n++;
            return n;
        }

        /** Every switch shows the draft, without moving. */
        void show() {
            for (int i = 0; i < cyclesOf.size(); i++) switches.get(i).set(on(cyclesOf.get(i)), null, false);
        }

        /** Puts every cycle of this group on or off in the draft, the switches easing over. */
        void setAll(boolean turnOn) {
            for (int i = 0; i < cyclesOf.size(); i++) {
                put(cyclesOf.get(i), turnOn);
                switches.get(i).set(turnOn, null, true);
            }
        }

        /** The badge and the row's spoken text follow the switches: the badge pops in, its number cross-fades, it pops out at zero. */
        void refresh(boolean animate) {
            int n = count();
            boolean show = n > 0;
            if (show) { // at zero the old number stays while the badge fades out
                badge.set(String.valueOf(n), animate && badgeShown ? Integer.signum(n - shownCount) : 0);
                shownCount = n;
            }
            if (!animate) {
                badge.animate().cancel();
                badge.setAlpha(1f);
                badge.setScaleX(1f);
                badge.setScaleY(1f);
                badge.setVisibility(show ? VISIBLE : INVISIBLE);
            } else if (show != badgeShown) Motion.pop(badge, show);
            badgeShown = show;
            fold.describe();
            String label = n > 0 ? "כיבוי הכול" : "הפעלת הכול"; // the one tap goes to "all off" unless nothing is on
            if (animate) Motion.swap(all, label); else all.setText(label);
            all.setContentDescription(label + " ב" + group.label + ", " + n + " מתוך " + cyclesOf.size() + " פעילים");
        }

        /** The last row of the open card: turns every cycle of this group off (or, when none is on, on). */
        private TextView allRow() {
            TextView t = Widgets.text(ctx, Type.TITLE, Colors.PRIMARY, Widgets.bold());
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(Ui.dpi(ctx, 56));
            t.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 12), Ui.dpi(ctx, 16), Ui.dpi(ctx, 12));
            t.setBackground(Ui.ripple(ctx, 0x00000000, 16));
            t.setClickable(true);
            t.setOnClickListener(v -> {
                boolean turnOn = count() == 0;
                setAll(turnOn);
                LearningCyclesScreen.this.refresh(true);
                t.announceForAccessibility("כל המסלולים ב" + group.label + (turnOn ? " הופעלו" : " כובו"));
            });
            t.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName("android.widget.Button");
                }
            });
            return t;
        }

        private View cycleRow(DailyLearning.Cycle c) {
            SwitchRow[] self = new SwitchRow[1];
            self[0] = new SwitchRow(ctx, c.label, null, on(c), () -> {
                boolean now = !on(c);
                put(c, now);
                self[0].set(now, null, true);
                LearningCyclesScreen.this.refresh(true);
            });
            switches.add(self[0]);
            return self[0];
        }
    }
}
