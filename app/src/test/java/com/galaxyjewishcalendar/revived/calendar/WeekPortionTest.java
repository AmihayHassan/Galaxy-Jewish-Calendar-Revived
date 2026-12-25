package com.galaxyjewishcalendar.revived.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import org.junit.Test;

public class WeekPortionTest {
    @Test public void everyDayOfTheWeekSaysTheSameShabbatsPortion() {
        for (int d = 20; d <= 26; d++) assertEquals("Dec " + d, "ויחי", WeekPortion.of(LocalDate.of(2026, 12, d))); // Sunday to Saturday
        assertEquals("the next day starts the next week", "שמות · שבת מברכים", WeekPortion.of(LocalDate.of(2026, 12, 27)));
    }

    @Test public void aFestivalShabbatHasNoPortionOfItsOwn() {
        assertNull("Shabbat chol hamoed Sukkot", WeekPortion.of(LocalDate.of(2026, 10, 3)));
        assertNull("the week before it too", WeekPortion.of(LocalDate.of(2026, 9, 28)));
    }

    @Test public void theIsraeliReadingIsFollowed() {
        // the diaspora, with a second day of Shavuot on Friday 11 June 2027, reads one portion behind
        assertEquals("נשא", WeekPortion.of(LocalDate.of(2027, 6, 12)));
    }

    @Test public void aSpecialShabbatAndMevarchimAreNamedAfterThePortion() {
        String shekalim = WeekPortion.of(LocalDate.of(2027, 3, 1));
        assertTrue(shekalim, shekalim.contains(" · שבת שקלים"));
        assertEquals("the Shabbat before Rosh Chodesh Shevat (which falls on a Shabbat)", "שמות · שבת מברכים", WeekPortion.of(LocalDate.of(2027, 1, 1)));
    }
}
