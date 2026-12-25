package com.galaxyjewishcalendar.revived.calendar.learning;

import com.galaxyjewishcalendar.revived.calendar.Letters;
import java.time.LocalDate;

/** What Rambam1, Rambam3 and SeferHaMitzvot share: the day they all began, and the books of the Mishneh Torah with their chapters. */
final class Rambam {
    private Rambam() {}

    /** 27 Nisan 5744 (hebcal: rambam1Base.js). */
    private static final LocalDate START = LocalDate.of(1984, 4, 29);

    /** The introduction, read before the books: four parts of three days each, as the item (or book) number each day ends at (hebcal: first4verses in rambam1Base.js). */
    private static final String[] INTRO = {"מסירת תורה שבעל פה", "מצוות עשה", "מצוות לא תעשה", "תוכן החיבור, ספרים"};
    private static final int[][] CUT = {{21, 33, 45}, {83, 166, 248}, {122, 245, 365}, {4, 9, 14}};

    /**
     * The books in order, each with its chapters (hebcal: mishnehTorah.json.js, but "סדר התפילה" has 5, not 4: the
     * cycles join its last two chapters, and those of "חמץ ומצה", into one day, see {@link #text}). The name follows
     * "הלכות" unless it starts with "-".
     */
    private static final String[] BOOK = (
        "יסודי התורה 10;דעות 7;תלמוד תורה 7;עבודה זרה וחוקות הגויים 12;תשובה 10;קריאת שמע 4;" +
        "תפילה וברכת כהנים 15;תפילין ומזוזה וספר תורה 10;ציצית 3;ברכות 11;מילה 3;-סדר התפילה 5;שבת 30;" +
        "-עירובין 8;שביתת עשור 3;שביתת יום טוב 8;חמץ ומצה 9;שופר וסוכה ולולב 8;שקלים 4;קידוש החודש 19;" +
        "תעניות 5;מגילה וחנוכה 4;אישות 25;גירושין 13;יבום וחליצה 8;נערה בתולה 3;סוטה 4;איסורי ביאה 22;" +
        "מאכלות אסורות 17;שחיטה 14;שבועות 12;נדרים 13;נזירות 10;ערכים וחרמין 8;כלאים 10;מתנות עניים 10;" +
        "תרומות 15;מעשרות 14;מעשר שני ונטע רבעי 11;ביכורים ושאר מתנות כהונה שבגבולין 12;שמיטה ויובל 13;" +
        "בית הבחירה 8;כלי המקדש והעובדין בו 10;ביאת מקדש 9;איסורי המזבח 7;מעשה הקרבנות 19;תמידים ומוספין 10;" +
        "פסולי המוקדשין 19;עבודת יום הכפורים 5;מעילה 8;קרבן פסח 10;חגיגה 3;בכורות 8;שגגות 15;מחוסרי כפרה 5;" +
        "תמורה 4;טומאת מת 25;פרה אדומה 15;טומאת צרעת 16;מטמאי משכב ומושב 13;שאר אבות הטומאות 20;" +
        "טומאת אוכלים 16;כלים 28;מקואות 11;נזקי ממון 14;גניבה 9;גזילה ואבידה 18;חובל ומזיק 8;" +
        "רוצח ושמירת נפש 13;מכירה 30;זכייה ומתנה 12;שכנים 14;שלוחין ושותפין 10;עבדים 9;שכירות 13;" +
        "שאלה ופיקדון 8;מלווה ולווה 27;טוען ונטען 16;נחלות 11;סנהדרין והעונשין המסורין להם 26;עדות 22;" +
        "ממרים 7;אבל 14;מלכים ומלחמות 12").split(";");
    private static final String[] NAME = new String[BOOK.length];
    private static final int[] CHAPTERS = new int[BOOK.length];

    static {
        for (int i = 0; i < BOOK.length; i++) {
            int space = BOOK[i].lastIndexOf(' ');
            NAME[i] = BOOK[i].startsWith("-") ? BOOK[i].substring(1, space) : "הלכות " + BOOK[i].substring(0, space);
            CHAPTERS[i] = Integer.parseInt(BOOK[i].substring(space + 1));
        }
    }

    /** The day's number within a cycle of that many days, or -1 before the cycle began. */
    static int dayOf(LocalDate day, int length) {
        return Books.place(START, day, length);
    }

    /** The reading units of a section (the introduction's four parts, then the books); in section {@code joined} the last two chapters are one unit. */
    private static int units(int section, int joined) {
        return section < INTRO.length ? CUT[section].length : CHAPTERS[section - INTRO.length] - (section == joined ? 1 : 0);
    }

    /** All units of a cycle: one per day for Rambam1, three per day for Rambam3. */
    static int units(int joined) {
        int n = 0;
        for (int s = 0; s < INTRO.length + BOOK.length; s++) n += units(s, joined);
        return n;
    }

    /** {section, first, last}: what unit {@code u} reads (chapters, or items of the introduction). */
    private static int[] unit(int u, int joined) {
        int[] at = Books.walk(u, s -> units(s, joined));
        int s = at[0];
        u = at[1];
        if (s < INTRO.length) return new int[] {s, u == 0 ? 1 : CUT[s][u - 1] + 1, CUT[s][u]};
        return new int[] {s, u + 1, u + 1 + (s == joined && u == units(s, joined) - 1 ? 1 : 0)};
    }

    /** The reading of {@code count} units from unit {@code first}; units of one section are put together ("פרקים א׳–ג׳"). */
    static String text(int first, int count, int joined) {
        StringBuilder out = new StringBuilder();
        int[] open = null;
        for (int i = 0; i <= count; i++) {
            int[] u = i < count ? unit(first + i, joined) : null;
            if (open != null && u != null && u[0] == open[0]) { open[2] = u[2]; continue; }
            if (open != null) {
                int s = open[0];
                if (out.length() > 0) out.append("; ");
                out.append(s < INTRO.length ? INTRO[s] : NAME[s - INTRO.length] + (open[1] == open[2] ? " פרק" : " פרקים"))
                        .append(' ').append(Letters.range(open[1], open[2]));
            }
            open = u;
        }
        return out.toString();
    }
}
