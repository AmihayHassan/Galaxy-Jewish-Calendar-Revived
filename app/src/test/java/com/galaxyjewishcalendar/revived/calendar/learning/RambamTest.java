package com.galaxyjewishcalendar.revived.calendar.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;
import org.junit.Test;

public class RambamTest {
    private static final LocalDate START = LocalDate.of(1984, 4, 29);

    @Test public void rambam1MatchesHebcal() throws Exception {
        LearningOracle.assertMatches("rambam1", new Rambam1());
    }

    @Test public void rambam1ReadsTheIntroductionThenOneChapterADay() {
        Rambam1 c = new Rambam1();
        assertNull(c.of(START.minusDays(1)));
        assertEquals("מסירת תורה שבעל פה א׳–כ״א", c.of(START));
        assertEquals("הלכות יסודי התורה פרק א׳", c.of(START.plusDays(12)));
    }

    @Test public void rambam3MatchesHebcal() throws Exception {
        LearningOracle.assertMatches("rambam3", new Rambam3());
    }

    @Test public void rambam3CanSpanTwoBooks() {
        Rambam3 c = new Rambam3();
        assertEquals("הלכות יסודי התורה פרקים א׳–ג׳", c.of(START.plusDays(4)));
        assertEquals("הלכות יסודי התורה פרק י׳; הלכות דעות פרקים א׳–ב׳", c.of(START.plusDays(7)));
    }

    @Test public void seferHaMitzvotMatchesHebcal() throws Exception {
        LearningOracle.assertMatches("sefer_hamitzvot", new SeferHaMitzvot());
    }

    @Test public void seferHaMitzvotListsMitzvotOfOneKindTogether() {
        SeferHaMitzvot c = new SeferHaMitzvot();
        assertNull(c.of(START.minusDays(1)));
        assertEquals("הקדמת הרמב״ם לספר המצוות", c.of(START));
        assertEquals("מצוות עשה א׳; מצוות לא תעשה א׳; מצוות עשה ב׳", c.of(START.plusDays(4)));
        assertEquals("מצוות עשה ג׳, ד׳, ט׳", c.of(START.plusDays(5)));
    }
}
