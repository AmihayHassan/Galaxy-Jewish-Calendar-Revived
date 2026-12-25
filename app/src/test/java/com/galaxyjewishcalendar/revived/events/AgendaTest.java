package com.galaxyjewishcalendar.revived.events;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.events.Agenda.Row;
import com.galaxyjewishcalendar.revived.events.Agenda.Scope;

import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class AgendaTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15); // 5 Tevet 5787

    private static Event event(long id, String title, LocalDate start, LocalDate end, Event.Repeat repeat) {
        return new Event(id, title, start, 600, end, 660, repeat, 0);
    }

    private static Event once(long id, String title, LocalDate d) { return event(id, title, d, d, Event.Repeat.ONCE); }

    private static List<Row> list(LocalDate today, String query, Scope scope, Event... events) {
        return new Agenda(today, Arrays.asList(events)).list(query, scope, Agenda.PAGE);
    }

    /** "date name" of every item, in page order. */
    private static List<String> items(List<Row> rows) {
        List<String> out = new ArrayList<>();
        for (Row r : rows) {
            for (Agenda.Holiday h : r.holidays) out.add(r.date + " " + h.name + (h.last.equals(r.date) ? "" : " .. " + h.last));
            if (r.portion != null) out.add(r.date + " " + r.portion);
            for (Event e : r.events) out.add(r.date + " " + e.title + (r.past ? " (past)" : ""));
        }
        return out;
    }

    private static LocalDate d(int y, int m, int day) { return LocalDate.of(y, m, day); }

    @Test public void theComingDaysListAPortionOnlyOnAShabbatThatIsThereAlready() {
        List<String> got = items(list(TODAY, "", Scope.ALL, once(1, "רופא", d(2026, 12, 24))));
        assertTrue(got.toString(), got.contains("2026-12-20 עשרה בטבת"));
        assertTrue(got.toString(), got.contains("2026-12-24 רופא"));
        assertTrue(got.toString(), got.contains("2027-01-09 פרשת וארא")); // Rosh Chodesh Shevat
        assertTrue(got.toString(), got.toString().indexOf("פרשת ויחי") < 0); // a plain Shabbat
    }

    @Test public void aHolidayOfSeveralDaysIsOneItem() {
        List<String> got = items(list(d(2026, 12, 1), "חנוכה", Scope.HOLIDAYS));
        assertEquals(Arrays.asList("2026-12-04 ערב חנוכה", "2026-12-05 חנוכה .. 2026-12-12"), got);
    }

    @Test public void aHolidayIsFoundByNameAtItsNextTime() {
        assertEquals(Arrays.asList("2027-04-21 ערב פסח", "2027-04-22 פסח", "2027-04-23 חול המועד פסח .. 2027-04-27", "2027-04-28 שביעי של פסח"),
                items(list(TODAY, "פסח", Scope.HOLIDAYS)));
        assertEquals(1, items(list(TODAY, "פורים קטן", Scope.HOLIDAYS)).stream().filter(s -> !s.contains("שושן")).count()); // years ahead
    }

    @Test public void theWaysPeopleWriteANameAllFindIt() {
        assertEquals("2027-01-23 ט״ו בשבט", items(list(TODAY, "טו בשבט", Scope.ALL)).get(0));
        assertTrue(items(list(TODAY, "ל\"ג בעומר", Scope.HOLIDAYS)).get(0).endsWith("ל״ג לעומר"));
        assertTrue(items(list(TODAY, "ט באב", Scope.HOLIDAYS)).toString().contains("תשעה באב"));
        List<String> fasts = items(list(TODAY, "צום", Scope.HOLIDAYS));
        assertEquals(fasts.toString(), 6, fasts.size());
        assertTrue(fasts.toString(), !fasts.toString().contains("יום הזיכרון"));
    }

    @Test public void aPortionIsFoundAtItsNextReading() {
        assertEquals(Collections.singletonList("2026-12-26 פרשת ויחי"), items(list(TODAY, "ויחי", Scope.PORTIONS)));
        assertEquals(Collections.singletonList("2026-12-26 פרשת ויחי"), items(list(TODAY, "פרשת ויחי", Scope.ALL)));
    }

    @Test public void aPortionIsFoundInEitherSpelling() {
        String[][] pairs = {{"מצורע", "מצרע"}, {"בחוקותי", "בחקתי"}, {"בהעלותך", "בהעלתך"}, {"ניצבים", "נצבים"}, {"פנחס", "פינחס"}};
        for (String[] p : pairs) assertTrue(p[0], items(list(TODAY, p[0], Scope.PORTIONS)).toString().contains(p[1]));
    }

    @Test public void twoPortionsReadTogetherAreFoundYearsAhead() {
        List<String> got = items(list(TODAY, "תזריע מצורע", Scope.PORTIONS)); // 5787 is a leap year: they are apart
        assertEquals(got.toString(), 1, got.size());
        assertTrue(got.toString(), got.get(0).startsWith("2028"));
        assertEquals(1, items(list(TODAY, "ויקהל", Scope.PORTIONS)).size()); // found this year: no later pair as well
    }

    @Test public void aHolidayIsFoundByAnInnerDaysName() {
        assertTrue(items(list(TODAY, "ראש השנה ב", Scope.HOLIDAYS)).toString().contains("ראש השנה"));
        assertTrue(items(list(TODAY, "ח חנוכה", Scope.HOLIDAYS)).toString().contains("חנוכה .."));
    }

    @Test public void theScopeKeepsTheOtherKindsOut() {
        Event e = once(1, "מסיבת חנוכה", d(2027, 1, 3));
        assertEquals(Collections.singletonList("2027-01-03 מסיבת חנוכה"), items(list(TODAY, "חנוכה", Scope.EVENTS, e)));
        assertEquals(Collections.singletonList("2027-01-03 מסיבת חנוכה"), items(list(TODAY, "", Scope.EVENTS, e)));
        assertTrue(items(list(TODAY, "חנוכה", Scope.HOLIDAYS, e)).toString().indexOf("מסיבת") < 0);
        assertTrue(items(list(TODAY, "", Scope.PORTIONS, e)).toString().indexOf("מסיבת") < 0);
    }

    @Test public void comingEventsSoonestFirstThenPastOnesLatestFirst() {
        Event old = once(1, "טיול א", d(2025, 1, 1)), lately = once(2, "טיול ב", d(2026, 11, 1)), soon = once(3, "טיול ג", d(2027, 3, 1));
        Event now = event(4, "טיול ד", d(2026, 12, 14), d(2026, 12, 16), Event.Repeat.ONCE); // still going on
        assertEquals(Arrays.asList("2026-12-15 טיול ד", "2027-03-01 טיול ג", "2026-11-01 טיול ב (past)", "2025-01-01 טיול א (past)"),
                items(list(TODAY, "טיול", Scope.EVENTS, old, lately, soon, now)));
        assertEquals(2, items(list(TODAY, "", Scope.EVENTS, old, lately, soon, now)).size()); // nothing typed: only what is coming
    }

    @Test public void aDailyEventIsListedOnceAndAWeeklyOneEachWeek() {
        Event daily = event(1, "יומי", d(2026, 1, 1), d(2026, 1, 1), Event.Repeat.DAILY);
        Event weekly = event(2, "שבועי", d(2026, 1, 1), d(2026, 1, 1), Event.Repeat.WEEKLY);
        List<String> got = items(list(TODAY, "", Scope.ALL, daily, weekly));
        assertEquals(1, got.stream().filter(s -> s.endsWith(" יומי")).count());
        assertTrue(got.toString(), got.stream().filter(s -> s.endsWith(" שבועי")).count() > 5);
        assertEquals(Collections.singletonList("2026-12-17 שבועי"), items(list(TODAY, "שבועי", Scope.EVENTS, weekly)));
    }

    @Test public void theEventsAreCapped() {
        List<Event> many = new ArrayList<>();
        for (int i = 0; i < Agenda.MAX_EVENTS + 50; i++) many.add(once(i, "א " + i, TODAY.plusDays(i)));
        Agenda a = new Agenda(TODAY, many);
        assertEquals(Agenda.MAX_EVENTS, items(a.list("א", Scope.EVENTS, Agenda.PAGE)).size());
        assertTrue(a.cut()); // and the page says so
        a.list("א 1", Scope.EVENTS, Agenda.PAGE);
        assertTrue(!a.cut());
    }

    @Test public void withNothingTypedAHolidayRunIsStillOneItem() {
        List<String> got = items(list(d(2026, 12, 6), "", Scope.HOLIDAYS)); // in the middle of Chanukah: it starts today
        assertEquals("2026-12-06 חנוכה .. 2026-12-12", got.get(0));
        assertEquals(got.toString(), 1, got.stream().filter(s -> s.contains("חנוכה")).count());
    }

    @Test public void withNothingTypedTheDatesComeTenAtATimeWithNoLastOne() {
        for (Scope scope : new Scope[] {Scope.ALL, Scope.HOLIDAYS, Scope.PORTIONS}) {
            Agenda a = new Agenda(TODAY, Collections.emptyList());
            List<String> first = items(a.list("", scope, Agenda.PAGE));
            assertEquals(scope.name(), Agenda.PAGE, a.list("", scope, Agenda.PAGE).size());
            assertTrue(a.more());
            List<Row> many = a.list("", scope, 30 * Agenda.PAGE); // years ahead
            assertEquals(scope.name(), 30 * Agenda.PAGE, many.size());
            assertEquals(first, items(many).subList(0, first.size())); // what was on the page stays
        }
        Agenda a = new Agenda(TODAY, Collections.singletonList(once(1, "רחוק", d(2035, 1, 1))));
        assertEquals(1, a.list("", Scope.EVENTS, Agenda.PAGE).size());
        assertTrue(!a.more());
    }

    @Test public void theCapKeepsTheLatestPastEventsAndADayIsInTimeOrder() {
        List<Event> old = new ArrayList<>();
        for (int i = 1; i <= Agenda.MAX_EVENTS + 5; i++) old.add(once(i, "א " + i, TODAY.minusDays(i)));
        List<String> got = items(new Agenda(TODAY, old).list("א", Scope.EVENTS, Agenda.PAGE));
        assertEquals("2026-12-14 א 1 (past)", got.get(0));
        assertEquals(Agenda.MAX_EVENTS, got.size());
        Event late = once(1, "ערב", TODAY), early = once(2, "בוקר", TODAY);
        late.startMin = 1200;
        assertEquals(Arrays.asList("2026-12-15 בוקר", "2026-12-15 ערב"), items(list(TODAY, "", Scope.EVENTS, late, early)));
    }

    @Test public void nothingFoundIsAnEmptyList() {
        assertTrue(list(TODAY, "אין כזה", Scope.ALL, once(1, "רופא", TODAY)).isEmpty());
    }
}
