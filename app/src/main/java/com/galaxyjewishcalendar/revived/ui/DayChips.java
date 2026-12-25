package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.widget.LinearLayout;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import java.util.function.IntConsumer;

/**
 * Seven round chips, Sunday first: which days of the week, with room around them as in a card of their own. It holds no memory of its own: the host gives the days (as bits, Sunday = bit 0)
 * and hears the bit of each chip that is tapped.
 */
final class DayChips extends LinearLayout {
    private static final int HEIGHT = 48;
    private final FillChip[] chips = new FillChip[7];

    DayChips(Context c, IntConsumer onTap) {
        super(c);
        setOrientation(HORIZONTAL);
        setPadding(Ui.dpi(c, 12), Ui.dpi(c, 8), Ui.dpi(c, 12), Ui.dpi(c, 12));
        for (int i = 0; i < 7; i++) {
            final int bit = 1 << i;
            chips[i] = new FillChip(c, ZmanReminderText.dayLetter(i), Type.TITLE, HEIGHT, "יום " + ZmanReminderText.dayLetter(i));
            chips[i].setOnClickListener(v -> onTap.accept(bit));
            LayoutParams lp = new LayoutParams(0, Ui.dpi(c, HEIGHT), 1);
            lp.setMargins(Ui.dpi(c, 3), 0, Ui.dpi(c, 3), 0);
            addView(chips[i], lp);
        }
    }

    void set(int days, boolean animate) {
        for (int i = 0; i < 7; i++) chips[i].set((days >> i & 1) != 0, animate);
    }
}
