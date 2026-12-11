package com.galaxyjewishcalendar.revived.events;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class AgendaTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15); // 5 Tevet 5787

    private static Event ev(String title, LocalDate d, int min, Event.Repeat r) { return new Event(1, title, d, min, d, min + 60, r, 0); }

    @Test public void comingDaysHaveTheirHolidaysAndEventsInTimeOrder() {
        List<Event> all = Arrays.asList(ev("ערב", TODAY.plusDays(2), 20 * 60, Event.Repeat.ONCE), ev("בוקר", TODAY.plusDays(2), 8 * 60, Event.Repeat.ONCE));
        List<Agenda.Day> days = Agenda.coming(TODAY, Agenda.DAYS, all);
        Agenda.Day withEvents = null;
        boolean fast = false;
        for (Agenda.Day d : days) {
            if (d.date.equals(TODAY.plusDays(2))) withEvents = d;
            if (d.info.names.contains("עשרה בטבת")) fast = true;
            assertTrue("only days with something on them", !d.info.names.isEmpty() || !d.events.isEmpty());
        }
        assertTrue("10 Tevet falls in the coming weeks", fast);
        assertEquals("בוקר", withEvents.events.get(0).title);
        assertEquals("ערב", withEvents.events.get(1).title);
        assertFalse(days.isEmpty());
        assertTrue(days.get(days.size() - 1).date.isBefore(TODAY.plusDays(Agenda.DAYS)));
    }

    @Test public void searchMatchesEveryWordInAnyOrderAndCase() {
        List<Event> all = Arrays.asList(ev("Doctor appointment", TODAY.plusDays(3), 600, Event.Repeat.ONCE), ev("יום הולדת לאמא", TODAY.minusDays(100), 600, Event.Repeat.GREG_YEARLY),
                ev("פגישה", TODAY.plusDays(1), 600, Event.Repeat.ONCE));
        assertEquals("Doctor appointment", Agenda.search("APPOINTMENT doctor", all, TODAY).get(0).event.title);
        assertEquals(1, Agenda.search("  הולדת   אמא ", all, TODAY).size());
        assertTrue(Agenda.search("חתונה", all, TODAY).isEmpty());
        Agenda.Hit birthday = Agenda.search("הולדת", all, TODAY).get(0);
        assertFalse(birthday.past);
        assertEquals("a yearly event shows its next date", TODAY.minusDays(100).plusYears(1), birthday.date);
    }

    @Test public void comingResultsFirstSoonestFirstThenPastOnesLatestFirst() {
        List<Event> all = Arrays.asList(ev("שיעור א", TODAY.minusDays(30), 600, Event.Repeat.ONCE), ev("שיעור ב", TODAY.plusDays(9), 600, Event.Repeat.ONCE),
                ev("שיעור ג", TODAY.minusDays(2), 600, Event.Repeat.ONCE), ev("שיעור ד", TODAY, 600, Event.Repeat.ONCE));
        List<Agenda.Hit> hits = Agenda.search("שיעור", all, TODAY);
        List<String> order = new ArrayList<>();
        for (Agenda.Hit h : hits) order.add(h.event.title);
        assertEquals(Arrays.asList("שיעור ד", "שיעור ב", "שיעור ג", "שיעור א"), order);
        assertTrue(hits.get(2).past);
    }

    @Test public void searchKeepsAtMostTheCap() {
        List<Event> all = new ArrayList<>();
        for (int i = 0; i < Agenda.MAX_HITS + 50; i++) all.add(ev("אירוע " + i, TODAY.plusDays(i), 600, Event.Repeat.ONCE));
        assertEquals(Agenda.MAX_HITS, Agenda.search("אירוע", all, TODAY).size());
    }
}
