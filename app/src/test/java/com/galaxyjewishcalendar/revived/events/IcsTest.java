package com.galaxyjewishcalendar.revived.events;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.events.Event.Repeat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class IcsTest {
    private static Event ev(String title, LocalDate d, Repeat r, int reminder) {
        return new Event(7, title, d, 9 * 60, d, 10 * 60 + 30, r, reminder);
    }

    @Test public void roundTripSimpleRepeats() {
        List<Event> in = new ArrayList<>();
        in.add(ev("פגישה, חשובה; מאוד", LocalDate.of(2026, 5, 10), Repeat.WEEKLY, 3));
        in.add(ev("יומי", LocalDate.of(2026, 5, 11), Repeat.DAILY, 0));
        in.add(ev("יום הולדת", LocalDate.of(2026, 6, 1), Repeat.GREG_YEARLY, 5));
        String text = Ics.write(in, 120, Instant.parse("2026-05-01T00:00:00Z"));
        Ics.Imported out = Ics.read(text, ZoneId.of("UTC"));
        assertEquals(3, out.events.size());
        assertEquals(0, out.unreadable);
        for (int i = 0; i < 3; i++) {
            Event a = in.get(i), b = out.events.get(i);
            assertEquals(a.title, b.title);
            assertEquals(a.start, b.start);
            assertEquals(a.startMin, b.startMin);
            assertEquals(a.endMin, b.endMin);
            assertEquals(a.repeat, b.repeat);
            assertEquals(a.reminder, b.reminder);
        }
    }

    @Test public void hebrewRepeatBecomesSeparateEvents() {
        List<Event> in = new ArrayList<>();
        in.add(ev("יום זכרון", LocalDate.of(2026, 9, 12), Repeat.HEB_YEARLY, 1)); // 1 Tishrei 5787
        String text = Ics.write(in, 120, Instant.parse("2026-05-01T00:00:00Z")); // 10 years
        int copies = Ics.copiesOf(in.get(0), 120);
        assertTrue("about ten copies, got " + copies, copies >= 10 && copies <= 11);
        assertEquals(copies, Ics.read(text, ZoneId.of("UTC")).events.size());
        assertTrue(!text.contains("RRULE"));
        assertEquals(copies, Ics.totalCopies(in, 120));
    }

    @Test public void longLinesFoldAndUnfold() {
        String title = "כותרת ארוכה מאוד ".repeat(12);
        Event e = ev(title, LocalDate.of(2026, 5, 10), Repeat.ONCE, 0);
        String text = Ics.write(List.of(e), 30, Instant.EPOCH);
        for (String l : text.split("\r\n")) assertTrue(l.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 75);
        assertEquals(title, Ics.read(text, ZoneId.of("UTC")).events.get(0).title);
    }

    @Test public void foreignFileAllDayUtcAndComplexRepeat() {
        String text = "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nSUMMARY:חג\r\nDTSTART;VALUE=DATE:20260510\r\nDTEND;VALUE=DATE:20260512\r\nEND:VEVENT\r\n"
                + "BEGIN:VEVENT\r\nSUMMARY:utc\r\nDTSTART:20260510T060000Z\r\nDTEND:20260510T070000Z\r\nRRULE:FREQ=WEEKLY;INTERVAL=2\r\n"
                + "BEGIN:VALARM\r\nTRIGGER:-PT10M\r\nEND:VALARM\r\nEND:VEVENT\r\nBEGIN:VEVENT\r\nSUMMARY:broken\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n";
        Ics.Imported r = Ics.read(text, ZoneId.of("Asia/Jerusalem"));
        assertEquals(2, r.events.size());
        assertEquals(1, r.unreadable);
        Event allDay = r.events.get(0);
        assertEquals(LocalDate.of(2026, 5, 11), allDay.end);
        assertEquals(0, allDay.startMin);
        Event utc = r.events.get(1);
        assertEquals(9 * 60, utc.startMin); // 06:00Z = 09:00 in Israel (summer time)
        assertEquals(Repeat.ONCE, utc.repeat);
        assertEquals(1, r.simplifiedRepeats);
        assertEquals(2, utc.reminder); // 10 minutes -> nearest choice is 5
    }

    @Test public void triggerMapping() {
        assertEquals(1, Ics.reminderIndex("PT0S"));
        assertEquals(3, Ics.reminderIndex("-PT15M"));
        assertEquals(4, Ics.reminderIndex("-PT1H"));
        assertEquals(5, Ics.reminderIndex("-P1D"));
        assertEquals(6, Ics.reminderIndex("-P1W"));
        assertEquals(0, Ics.reminderIndex("PT5M"));
        assertEquals(0, Ics.reminderIndex(null));
    }

    @Test public void fastHebrewDatesMatchDayByDay() {
        LocalDate[] starts = {LocalDate.of(2026, 9, 12), LocalDate.of(2026, 3, 20), LocalDate.of(2025, 11, 22), LocalDate.of(2024, 3, 1)};
        for (LocalDate st : starts) {
            for (Repeat r : new Repeat[] {Repeat.HEB_MONTHLY, Repeat.HEB_YEARLY}) {
                Event e = ev("x", st, r, 0);
                List<LocalDate> slow = new ArrayList<>();
                LocalDate limit = st.plusMonths(120);
                for (LocalDate d = st; d.isBefore(limit); d = d.plusDays(1)) if (e.occursOn(d)) slow.add(d);
                assertEquals(st + " " + r, slow, Ics.hebrewDates(e, 120));
            }
        }
    }
}
