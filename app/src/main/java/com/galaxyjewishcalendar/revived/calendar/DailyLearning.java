package com.galaxyjewishcalendar.revived.calendar;

import com.galaxyjewishcalendar.revived.calendar.learning.AmudCalc;
import com.galaxyjewishcalendar.revived.calendar.learning.ArukhHaShulchanCalc;
import com.galaxyjewishcalendar.revived.calendar.learning.BavliCalc;
import com.galaxyjewishcalendar.revived.calendar.learning.Calc;
import com.galaxyjewishcalendar.revived.calendar.learning.ChofetzChaim;
import com.galaxyjewishcalendar.revived.calendar.learning.MishnaYomi;
import com.galaxyjewishcalendar.revived.calendar.learning.NachYomi;
import com.galaxyjewishcalendar.revived.calendar.learning.PerekYomi;
import com.galaxyjewishcalendar.revived.calendar.learning.Rambam1;
import com.galaxyjewishcalendar.revived.calendar.learning.Rambam3;
import com.galaxyjewishcalendar.revived.calendar.learning.SeferHaMitzvot;
import com.galaxyjewishcalendar.revived.calendar.learning.ShemiratHalashon;
import com.galaxyjewishcalendar.revived.calendar.learning.TanyaCalc;
import com.galaxyjewishcalendar.revived.calendar.learning.TehillimCalc;
import com.galaxyjewishcalendar.revived.calendar.learning.YerushalmiCalc;
import com.galaxyjewishcalendar.revived.calendar.learning.YerushalmiOzCalc;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Daily learning (לימוד יומי): the day's portion in each study cycle, for any date, with no network. Each cycle is worked
 * out in {@code calendar/learning} from a few facts about its books (the schedules follow @hebcal/learning, BSD-2-Clause,
 * and a test compares every day from 1900 (or the cycle's start) to 2400 with it); this class only lists the cycles and picks the day's portions.
 */
public final class DailyLearning {
    private DailyLearning() {}

    /** The kinds of study, for the settings page: a name and a fixed line naming what is inside, so a cycle can be found before opening. */
    public enum Group {
        GEMARA("גמרא", "בבלי, ירושלמי, עמוד יומי"),
        MISHNA("משנה", "משנה יומית, פרק יומי"),
        TANAKH("תנ״ך ותהילים", "נ״ך יומי, תהילים"),
        RAMBAM("רמב״ם והלכה", "רמב״ם, ספר המצוות, ערוך השולחן"),
        MUSAR("מוסר וחסידות", "חפץ חיים, שמירת הלשון, תניא");

        public final String label, contents;

        Group(String label, String contents) { this.label = label; this.contents = contents; }

        /** The cycles of this group, in the order the card lists them. */
        public List<Cycle> cycles() {
            List<Cycle> out = new ArrayList<>();
            for (Cycle c : Cycle.values()) if (c.group == this) out.add(c);
            return out;
        }
    }

    /** The study cycles, in the order the card lists them (group by group). The id names the saved setting and the test fingerprint. */
    public enum Cycle {
        BAVLI("bavli", "דף יומי בבלי", Group.GEMARA, new BavliCalc()),
        YERUSHALMI("yerushalmi", "ירושלמי יומי (וילנא)", Group.GEMARA, new YerushalmiCalc()),
        YERUSHALMI_OZ("yerushalmi_oz", "ירושלמי יומי (עוז והדר)", Group.GEMARA, new YerushalmiOzCalc()),
        AMUD("amud", "עמוד יומי (דרשו)", Group.GEMARA, new AmudCalc()),
        MISHNA("mishna", "משנה יומית", Group.MISHNA, new MishnaYomi()),
        PEREK("perek", "פרק יומי במשנה", Group.MISHNA, new PerekYomi()),
        NACH("nach", "נ״ך יומי", Group.TANAKH, new NachYomi()),
        TEHILLIM("tehillim", "תהילים לפי ימי החודש", Group.TANAKH, new TehillimCalc()),
        RAMBAM1("rambam1", "רמב״ם פרק אחד ליום", Group.RAMBAM, new Rambam1()),
        RAMBAM3("rambam3", "רמב״ם שלושה פרקים ליום", Group.RAMBAM, new Rambam3()),
        SEFER_HAMITZVOT("sefer_hamitzvot", "ספר המצוות לרמב״ם", Group.RAMBAM, new SeferHaMitzvot()),
        ARUKH_HASHULCHAN("arukh_hashulchan", "ערוך השולחן היומי", Group.RAMBAM, new ArukhHaShulchanCalc()),
        CHOFETZ_CHAIM("chofetz_chaim", "חפץ חיים", Group.MUSAR, new ChofetzChaim()),
        SHEMIRAT_HALASHON("shemirat_halashon", "שמירת הלשון", Group.MUSAR, new ShemiratHalashon()),
        TANYA("tanya", "תניא יומי", Group.MUSAR, new TanyaCalc());

        public final String id, label;
        public final Group group;
        private final Calc calc;

        Cycle(String id, String label, Group group, Calc calc) { this.id = id; this.label = label; this.group = group; this.calc = calc; }
    }

    /** One day's portion in one cycle. */
    public static final class Portion {
        public final Cycle cycle;
        public final String text;

        Portion(Cycle cycle, String text) { this.cycle = cycle; this.text = text; }
    }

    /** The day's portion in that cycle, or null when the cycle has none that day (Yom Kippur, or before it began). */
    public static String of(Cycle c, LocalDate day) { return c.calc.of(day); }

    /** The day's portions in the given cycles, in their order; cycles without a portion that day are left out. */
    public static List<Portion> of(LocalDate day, Iterable<Cycle> cycles) {
        List<Portion> out = new ArrayList<>();
        for (Cycle c : cycles) {
            String s = of(c, day);
            if (s != null) out.add(new Portion(c, s));
        }
        return out;
    }
}
