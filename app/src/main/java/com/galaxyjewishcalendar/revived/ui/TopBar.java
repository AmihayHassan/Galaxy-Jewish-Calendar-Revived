package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;

/**
 * The one title bar of the app: a round 48 dp button (close or back) at the start (right), then the title (20 sp bold), then optional
 * extras at the end. Pages use the filled bar (56 dp high), cards the same bar without its fill (76 dp, see {@link #CARD_Y}).
 */
final class TopBar extends LinearLayout {
    // dp: a card's bar. Its X, bell, pill and title share one line, CARD_Y down, and the X and bell are CARD_Y in from the side edge: the centre of a circle that touches
    // the card's top and side (bigger than the corner's own 28 dp curve, pushed into the corner). The pill's round end is concentric with the X.
    static final int CARD_HEIGHT = 76, CARD_Y = 44;
    private final TextView title;
    private final boolean card; // a card's bar (not a page's): its title is centred on the card

    TopBar(Context c, int iconRes, String iconDescription, Runnable onIcon, boolean filled) {
        super(c);
        card = !filled;
        if (filled) setBackgroundColor(Colors.BAR);
        // a card's bar sits at the very top, under the handle's line: its row is CARD_Y down
        setGravity(filled ? Gravity.CENTER_VERTICAL : Gravity.TOP);
        setBaselineAligned(false); // a text at the top would otherwise follow the title's baseline, 24 dp lower
        setPadding(Ui.dpi(c, filled ? 4 : CARD_Y - 24), filled ? 0 : Ui.dpi(c, CARD_Y - 24), Ui.dpi(c, filled ? 12 : CARD_Y - 24), 0);
        ImageView icon = new ImageView(c);
        icon.setImageResource(iconRes);
        icon.setColorFilter(Colors.ON_SURFACE);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setPadding(Ui.dpi(c, 8), Ui.dpi(c, 8), Ui.dpi(c, 8), Ui.dpi(c, 8)); // a 32 dp symbol in the 48 dp target
        icon.setContentDescription(iconDescription);
        icon.setBackground(Ui.ripple(c, 0x00000000, 24));
        icon.setClickable(true);
        icon.setOnClickListener(v -> onIcon.run());
        addView(icon, new LayoutParams(Ui.dpi(c, 48), Ui.dpi(c, 48)));
        title = Widgets.text(c, Type.HEADING, Colors.ON_SURFACE, Widgets.bold());
        // right = start (the screen is always right to left; setPaddingRelative came out mirrored)
        if (filled) title.setPadding(0, 0, Ui.dpi(c, 8), 0);
        else { // a card's: the text's middle is on the row's line, CARD_Y down (the bar's padding above moves the box; this pads the text to the line)
            int above = CARD_Y - 24, nudge = 2 * CARD_Y - CARD_HEIGHT - above;
            title.setPadding(0, Ui.dpi(c, Math.max(0, nudge)), 0, Ui.dpi(c, Math.max(0, -nudge)));
            title.setMinHeight(Ui.dpi(c, CARD_HEIGHT - above));
            title.setGravity(Gravity.CENTER_VERTICAL | Gravity.START); // centred in onMeasure when the card has room for it
        }
        Ui.heading(title);
        addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
    }

    /**
     * A card's title stands exactly in the middle of the card, whatever sits at its ends (the pill that comes and goes, a bell, the checklist):
     * both sides keep as much room as the wider side needs, the X's circle or the buttons at the end. When the text is too wide for that (a large
     * font), it falls back to the room that is left, next to the X.
     */
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        LayoutParams t = (LayoutParams) title.getLayoutParams();
        t.leftMargin = t.rightMargin = 0;
        super.onMeasure(widthSpec, heightSpec);
        if (!card) return;
        int w = getMeasuredWidth(), end = getPaddingLeft(), start = Ui.dpi(getContext(), CARD_Y + 24);
        for (int i = 2; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v.getVisibility() == GONE) continue;
            LayoutParams p = (LayoutParams) v.getLayoutParams();
            end += v.getMeasuredWidth() + p.leftMargin + p.rightMargin;
        }
        // right = start, left = end (the screen is always right to left): the side with less on it gets the difference as margin
        boolean fits = w - 2 * Math.max(start, end) >= title.getPaint().measureText(title.getText().toString()) + 1;
        title.setGravity(Gravity.CENTER_VERTICAL | (fits ? Gravity.CENTER_HORIZONTAL : Gravity.START));
        if (!fits) return;
        if (end > start) t.rightMargin = end - start; else t.leftMargin = start - end;
        super.onMeasure(widthSpec, heightSpec);
    }

    /**
     * Puts {@code v} right after the title, at a place that does not depend on what follows it (call before adding that): a date whose width changes with the calendar
     * would move a centred pill. The free room goes after the pill. With a large font it is as {@link #centre}.
     */
    static void pin(LinearLayout row, View title, View v) {
        Context c = row.getContext();
        if (c.getResources().getConfiguration().fontScale >= 1.5f) { centre(row, title, v); return; }
        title.setLayoutParams(new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        LayoutParams p = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        p.setMarginStart(Ui.dpi(c, 12));
        row.addView(v, p);
        row.addView(new View(c), new LayoutParams(0, 1, 1));
    }

    /** The same for any row whose title (added with weight 1) is its first view. */
    static void centre(LinearLayout row, View title, View v) {
        Context c = row.getContext();
        if (c.getResources().getConfiguration().fontScale >= 1.5f) { // no room to spare: the title keeps giving way, the pill and what follows keep their size
            row.addView(v, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            return;
        }
        title.setLayoutParams(new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        row.addView(new View(c), new LayoutParams(0, 1, 1));
        row.addView(v, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        row.addView(new View(c), new LayoutParams(0, 1, 1));
    }

    /** The bar of the cards (add it with {@link Sheet#headerBar}): close and the title. The "היום" pill goes in with {@link #atEnd} (nothing else at the end), or is added right before the card's button at the end (the title stays in the middle of the card, so the pill cannot stand between). */
    static TopBar dayCard(Context c, Sheet sheet, String title) {
        TopBar bar = new TopBar(c, R.drawable.ic_close, "סגירה", sheet::dismiss, false);
        bar.setTitle(title);
        bar.setLayoutParams(cardSize(c));
        return bar;
    }

    /** {@code v} alone at the end (left), a pill's round end around the same centre as the X's circle. */
    void atEnd(View v) {
        LayoutParams p = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        p.setMarginEnd(Ui.dpi(getContext(), 8)); // the pill's edge is 28 dp in: its 16 dp end cap shares the X's centre (CARD_Y - 16, less the bar's 20)
        addView(v, p);
    }

    TextView title() { return title; }

    void setTitle(CharSequence s) { title.setText(s); }

    /** The size a card's bar asks for: the bar of a page, and 20 dp above it for the buttons that stand in the corner circle. */
    static LayoutParams cardSize(Context c) { return new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, CARD_HEIGHT)); }

    /** The size every page's bar asks for. */
    static LayoutParams size(Context c) { return new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)); }
}
