package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.style.ImageSpan;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import java.time.LocalDate;

/** The picture that leads a start or end of Shabbat or a holiday, on the home card and on the times card: the two candles, or the havdalah candle. */
final class MomentIcon {
    private MomentIcon() {}

    /** The drawable of this moment, or 0 for none: the end of a minor fast has no candle (no havdalah is said). */
    static int of(ShabbatLine.Moment m, LocalDate day) {
        if (m.at == ShabbatLine.Time.CANDLES) return R.drawable.ic_shabbat;
        if (m.at == ShabbatLine.Time.DAWN || m.at == ShabbatLine.Time.SUNSET) return R.drawable.ic_fast; // a fast begins
        return m.at == ShabbatLine.Time.STARS && ShabbatLine.isRestDay(day) ? R.drawable.ic_havdalah : 0;
    }

    /** {@code text} led by the moment's picture (in {@code color}), or just the text when it has none. */
    static CharSequence lead(Context c, ShabbatLine.Moment m, LocalDate day, CharSequence text, int color, int sizeDp) {
        int pic = of(m, day);
        if (pic == 0) return text;
        // the evening Yom Kippur comes in the candles are lit and the fast begins: both pictures, the candles first
        boolean fastEve = m.at == ShabbatLine.Time.CANDLES && m.label.endsWith("הצום");
        return with(c, pic, color, sizeDp, fastEve ? with(c, R.drawable.ic_fast, color, sizeDp, text, true) : text, true);
    }

    /**
     * The three stars of every "צאת" (an end): {@code text} with them at its far end, which is the left in Hebrew text; with {@code ltr} (a bare time, read left to
     * right) in front of it instead. Other moments come back unchanged.
     */
    static CharSequence trail(Context c, ShabbatLine.Moment m, CharSequence text, int color, int sizeDp, boolean ltr) {
        return m.at == ShabbatLine.Time.STARS ? with(c, R.drawable.ic_stars, color, sizeDp, text, ltr) : text;
    }

    private static CharSequence with(Context c, int pic, int color, int sizeDp, CharSequence text, boolean before) {
        Drawable d = c.getDrawable(pic).mutate();
        d.setTint(color);
        d.setBounds(0, 0, Ui.dpi(c, sizeDp), Ui.dpi(c, sizeDp));
        SpannableStringBuilder icon = new SpannableStringBuilder("\uFFFC");
        icon.setSpan(new Centred(d), 0, 1, 0);
        return before ? icon.append(' ').append(text) : new SpannableStringBuilder(text).append(' ').append(icon);
    }

    /**
     * A picture centred on the line of letters, not sitting on its bottom edge: when it is taller than the letters the line grows equally above and below,
     * so the words stay centred in their view and level with the time beside them.
     */
    private static final class Centred extends ImageSpan {
        Centred(Drawable d) { super(d, ALIGN_BOTTOM); }

        @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            if (fm != null) {
                int extra = (getDrawable().getBounds().height() - (fm.descent - fm.ascent) + 1) / 2;
                if (extra > 0) { fm.ascent -= extra; fm.top -= extra; fm.descent += extra; fm.bottom += extra; }
            }
            return getDrawable().getBounds().right;
        }

        @Override public void draw(Canvas c, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {
            Paint.FontMetricsInt f = paint.getFontMetricsInt();
            c.save();
            c.translate(x, y + (f.ascent + f.descent) / 2f - 0.05f * paint.getTextSize() - getDrawable().getBounds().height() / 2f); // the middle of the letters, which sit above the middle of the line (it counts the descender)
            getDrawable().draw(c);
            c.restore();
        }
    }
}
