package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import java.util.function.IntConsumer;

/**
 * The repeat part of a card, the same in the event and in the time-of-day reminder: the "חזרה" row that opens the sheet with its value,
 * under it the day chips (for days picked by hand), what the repeat means in one line, and when it comes next (opens the list).
 */
final class RepeatBlock extends LinearLayout {
    private final TextView value, says, nextText;
    private final DayChips chips;
    private final DaysLine line;
    private final LinearLayout more, nextBox;
    private final View chev, rowChevron;
    private final LinearLayout row;

    /** The card for it: the highlight of the rows reaches into the card's padding, so nothing in or above it clips. */
    static LinearLayout card(Context c) {
        LinearLayout opts = Widgets.card(c, 20);
        opts.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 6), Ui.dpi(c, 16), Ui.dpi(c, 6)); // the highlight of the first and last row keeps clear of the card's edge
        opts.setClipToPadding(false);
        opts.setClipChildren(false);
        return opts;
    }

    RepeatBlock(Context c, Runnable pick, IntConsumer toggleDay, Runnable showNext) {
        super(c);
        setOrientation(VERTICAL);
        setClipChildren(false);
        value = Widgets.text(c, Type.TITLE, Colors.PRIMARY, Widgets.bold());
        rowChevron = Widgets.chevron(c);
        row = Widgets.linkRow(c, R.drawable.ic_repeat, "חזרה", null, pick, value, rowChevron);
        addView(Widgets.bleed(row, 10));
        chips = new DayChips(c, toggleDay);
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        dp.setMargins(-Ui.dpi(c, 16), 0, -Ui.dpi(c, 16), 0); // the card's own padding is taken back: the chips sit as they do in the times-of-day card
        addView(chips, dp);
        // under the row: what it means, and when it comes next; lined up with the title, after the icon
        more = Widgets.column(c);
        more.setPadding(0, 0, Ui.dpi(c, 36), Ui.dpi(c, 6)); // right = start (the screen is always right to left)
        more.setClipToPadding(false);
        says = Widgets.text(c, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        more.addView(says);
        line = new DaysLine(c, Type.BODY, Colors.ON_SURFACE_DIM); // the same sentence for days picked by hand, with a slot for each day
        more.addView(line);
        nextBox = Widgets.row(c);
        nextBox.setMinimumHeight(Ui.dpi(c, 48));
        nextBox.setBackground(Ui.ripple(c, 0x00000000, 12));
        nextText = Widgets.text(c, Type.BODY, Colors.PRIMARY, Widgets.bold());
        nextText.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE); // TalkBack says when the line changes
        nextBox.addView(nextText, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        chev = Widgets.icon(c, R.drawable.ic_chev_left, Colors.PRIMARY, 24);
        nextBox.addView(chev);
        nextBox.setOnClickListener(v -> { if (nextBox.isClickable()) showNext.run(); });
        Widgets.bleed(nextBox, 10);
        ((LinearLayout.LayoutParams) nextBox.getLayoutParams()).topMargin = Ui.dpi(c, 4);
        more.addView(nextBox);
        addView(more);
    }

    /** The repeat is set and cannot be changed: the row only says it. */
    void fixed(boolean fixed) {
        row.setClickable(!fixed);
        row.setFocusable(true);
        rowChevron.setVisibility(fixed ? GONE : VISIBLE);
    }

    /** A row of its own between the chips and the lines below (the day of a one-time reminder). */
    void addBeforeMore(View row) { addView(row, indexOfChild(more)); }

    /**
     * The row's value; the chips and the letters of {@code days} when they are picked by hand ({@code custom}), else the plain sentence
     * {@code sentence} (nothing when empty); {@code tail} follows the letters (" בשעה 22:36").
     */
    void set(String valueText, boolean custom, int days, String sentence, String tail, boolean animate) {
        FormPage.set(value, valueText, animate);
        FormPage.show(chips, custom, animate);
        chips.set(days, animate);
        boolean plain = !custom && !sentence.isEmpty();
        FormPage.show(says, plain, animate);
        if (plain) FormPage.set(says, sentence, animate);
        boolean shown = line.getVisibility() == VISIBLE;
        FormPage.show(line, custom && days != 0 && !(days == ZmanReminder.EVERY_DAY && tail.isEmpty()), animate); // no days chosen, or only "כל יום" over seven chips that say it: nothing to add
        if (custom) line.set(days, tail, animate && shown);
    }

    /** What is under the row at all (an event that does not repeat has nothing to say). */
    void showMore(boolean on, boolean animate) { FormPage.show(more, on, animate); }

    /** The line of the next time: {@code text} null hides it; {@code list} says that it opens the list of the times after it. */
    void next(String text, int color, boolean list, String description, boolean animate) {
        nextBox.setVisibility(text == null ? GONE : VISIBLE);
        if (text == null) return;
        nextText.setTextColor(color);
        FormPage.set(nextText, text, animate);
        chev.setVisibility(list ? VISIBLE : GONE);
        nextBox.setClickable(list);
        nextBox.setContentDescription(description);
    }
}
