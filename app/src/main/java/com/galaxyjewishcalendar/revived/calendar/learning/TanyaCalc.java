package com.galaxyjewishcalendar.revived.calendar.learning;

import com.galaxyjewishcalendar.revived.calendar.Letters;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Tanya Yomi: the cycle runs from 19 Kislev to 18 Kislev, one table for a cycle year with an Adar II and one for the
 * others. Each day either stays on the chapter of the day before or moves to the next one, so a table is one bit per day
 * (1 = next chapter). The bits are the chapter of each day in @hebcal/learning (tanyaYomi.json.js).
 */
public final class TanyaCalc implements Calc {
    private static final String[] BOOK = {"לקוטי אמרים פרק", "שער היחוד והאמונה פרק", "אגרת התשובה פרק", "אגרת הקודש סימן", "קונטרס אחרון סימן"};
    private static final int[] CHAPTERS = {53, 12, 12, 32, 9};
    /** Bits of the chapter to move to on each day of the cycle after its first, in hex (a leap-year cycle has 384, others 354). */
    private static final String REGULAR = "ad2a5589554aa49250a2942808411021214625224b4c814aac8d2d334414450a250a5100a1180404287e400dc";
    private static final String LEAP = "cb43264c293264c183060418312100820420102860c10a2274990064ab11a74cd41468c1a154200a20a0102143f20037";
    /** Days of each month by month number (Nisan 1 ... Adar 12, Adar II 13) in a table, whose Cheshvan and Kislev have 30. */
    private static final int[] DAYS = {0, 30, 29, 30, 29, 30, 29, 30, 30, 30, 29, 30, 29, 29};
    private static final int[] MONTHS = {7, 8, 9, 10, 11, 12, 13, 1, 2, 3, 4, 5, 6}; // Tishrei first
    /** What a day moves to: the title page, the approbation (leap-year cycles only), the foreword, then every chapter. */
    private static final List<String> CHAPTER = chapters();

    private static List<String> chapters() {
        List<String> all = new ArrayList<>(Arrays.asList("לקוטי אמרים, שער הספר", "לקוטי אמרים, הסכמות", "לקוטי אמרים, הקדמת המלקט"));
        for (int b = 0; b < BOOK.length; b++) {
            if (b == 1) all.add("שער היחוד והאמונה, חינוך קטן");
            for (int c = 1; c <= CHAPTERS[b]; c++) all.add(BOOK[b] + " " + Letters.number(c));
        }
        return all;
    }

    @Override public String of(LocalDate day) {
        JewishDate h = new JewishDate(day);
        int m = h.getJewishMonth(), d = h.getJewishDayOfMonth(), y = h.getJewishYear();
        boolean early = m == JewishDate.TISHREI || m == JewishDate.CHESHVAN || (m == JewishDate.KISLEV && d < 19);
        boolean leap = JewishDate.isJewishLeapYear(early ? y - 1 : y);
        int n = Math.floorMod(before(m, leap) + d - before(JewishDate.KISLEV, leap) - 19, before(0, leap)); // days into the cycle
        String bits = leap ? LEAP : REGULAR;
        int chapter = 0;
        for (int i = 0; i < n; i++) chapter += Character.digit(bits.charAt(i / 4), 16) >> (3 - i % 4) & 1;
        return CHAPTER.get(!leap && chapter > 0 ? chapter + 1 : chapter);
    }

    /** Days of the table before this month, counting from 1 Tishrei (0 for the length of the whole table). */
    private static int before(int month, boolean leap) {
        int n = 0;
        for (int k : MONTHS) {
            if (k == month) break;
            n += k == 13 && !leap ? 0 : DAYS[k] + (k == 12 && leap ? 1 : 0);
        }
        return n;
    }
}
