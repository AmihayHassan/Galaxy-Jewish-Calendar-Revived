package com.galaxyjewishcalendar.revived.events;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
        in.add(ev("ישיבת צוות", LocalDate.of(2026, 5, 11), Repeat.DAYS, 2)); // a Monday
        in.get(3).days = 1 << 1 | 1 << 3; // Monday and Wednesday
        String text = Ics.write(in, 120, Instant.parse("2026-05-01T00:00:00Z"));
        Ics.Imported out = Ics.read(text, ZoneId.of("UTC"));
        assertEquals(4, out.events.size());
        assertEquals(0, out.unreadable);
        assertEquals("a standard weekly rule, so other calendars read it too", 0, out.simplifiedRepeats);
        for (int i = 0; i < 4; i++) {
            Event a = in.get(i), b = out.events.get(i);
            assertEquals(a.title, b.title);
            assertEquals(a.start, b.start);
            assertEquals(a.startMin, b.startMin);
            assertEquals(a.endMin, b.endMin);
            assertEquals(a.repeat, b.repeat);
            assertEquals(a.reminder, b.reminder);
            assertEquals(a.days, b.days);
        }
    }

    @Test public void aReminderThatRingsOnShabbatKeepsRingingThroughExportAndImport() {
        Event on = ev("מצלצל", LocalDate.of(2026, 5, 10), Repeat.DAILY, 3), off = ev("שקט", LocalDate.of(2026, 5, 10), Repeat.DAILY, 3);
        on.shabbat = true;
        Ics.Imported out = Ics.read(Ics.write(java.util.Arrays.asList(on, off), 120, Instant.parse("2026-05-01T00:00:00Z")), ZoneId.of("UTC"));
        assertTrue(out.events.get(0).shabbat);
        assertFalse(out.events.get(1).shabbat);
    }

    private static String file(String prodId, String extra) {
        return "BEGIN:VCALENDAR\r\nVERSION:2.0\r\n" + prodId + "BEGIN:VEVENT\r\nUID:a@b\r\nDTSTAMP:20260501T000000Z\r\n"
                + "DTSTART:20260510T090000\r\nDTEND:20260510T100000\r\nSUMMARY:x\r\nRRULE:FREQ=DAILY\r\n" + extra + "END:VEVENT\r\nEND:VCALENDAR\r\n";
    }

    @Test public void aFileOfOursFromBeforeTheShabbatSwitchKeepsItsEventsRingingAsTheyDid() {
        String old = file("PRODID:-//Galaxy Jewish Calendar Revived//HE\r\n", ""); // no X-GJC-SHABBAT line at all
        assertTrue("same as an upgraded phone", Ics.read(old, ZoneId.of("UTC")).events.get(0).shabbat);
        assertFalse("a line that says 0 wins", Ics.read(file("PRODID:-//Galaxy Jewish Calendar Revived//HE\r\n", "X-GJC-SHABBAT:0\r\n"), ZoneId.of("UTC")).events.get(0).shabbat);
    }

    @Test public void anotherCalendarsEventsStaySilentOnShabbat() {
        assertFalse(Ics.read(file("PRODID:-//Google Inc//Google Calendar 70.9054//EN\r\n", ""), ZoneId.of("UTC")).events.get(0).shabbat);
        assertFalse("no PRODID at all", Ics.read(file("", ""), ZoneId.of("UTC")).events.get(0).shabbat);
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
        String title = "כותרת ארוכה מאוד ".repeat(11);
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

    private static Ics.Imported read(String... lines) {
        return Ics.read("BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\n" + String.join("\r\n", lines) + "\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n", ZoneId.of("Asia/Jerusalem"));
    }

    @Test public void aNamedTimeZoneIsConvertedToThePhonesZone() {
        Event e = read("SUMMARY:x", "DTSTART;TZID=America/New_York:20260610T090000", "DTEND;TZID=America/New_York:20260610T100000").events.get(0);
        assertEquals("09:00 in New York is 16:00 in Israel", 16 * 60, e.startMin);
        assertEquals(17 * 60, e.endMin);
    }

    @Test public void aDurationGivesTheEnd() {
        Event e = read("SUMMARY:x", "DTSTART:20260610T090000", "DURATION:PT1H30M").events.get(0);
        assertEquals(10 * 60 + 30, e.endMin);
    }

    @Test public void anAllDayEventHasNoReminderThatWouldRingAtMidnight() {
        Event e = read("SUMMARY:x", "DTSTART;VALUE=DATE:20260610", "BEGIN:VALARM", "TRIGGER:-PT15H", "END:VALARM").events.get(0);
        assertEquals(0, e.reminder);
        assertEquals(1, read("SUMMARY:x", "DTSTART:20260610T090000", "BEGIN:VALARM", "TRIGGER:-PT15M", "END:VALARM").events.size());
    }

    @Test public void cancelledAndChangedOccurrencesAreLeftOut() {
        Ics.Imported r = read("SUMMARY:x", "DTSTART:20260610T090000", "STATUS:CANCELLED");
        assertEquals(0, r.events.size());
        assertEquals(1, r.skipped);
        r = read("SUMMARY:x", "DTSTART:20260617T090000", "RECURRENCE-ID:20260617T090000");
        assertEquals(0, r.events.size());
        assertEquals(1, r.skipped);
    }

    @Test public void aWeeklyRuleKeepsItsDays() {
        Event e = read("SUMMARY:x", "DTSTART:20260614T090000", "RRULE:FREQ=WEEKLY;BYDAY=MO,WE").events.get(0); // 14 June 2026 is a Sunday
        assertEquals(Repeat.DAYS, e.repeat);
        assertEquals(1 << 1 | 1 << 3, e.days);
        assertEquals("the start is a day the rule names", LocalDate.of(2026, 6, 15), e.start);
        assertEquals(Repeat.WEEKLY, read("SUMMARY:x", "DTSTART:20260614T090000", "RRULE:FREQ=WEEKLY;BYDAY=SU").events.get(0).repeat);
        assertEquals(Event.WEEKDAYS, read("SUMMARY:x", "DTSTART:20260614T090000", "RRULE:FREQ=WEEKLY;BYDAY=SU,MO,TU,WE,TH").events.get(0).days);
    }

    @Test public void aRuleOfDaysThatIsNotPlainWeekdaysIsSimplified() {
        for (String rule : new String[] {"FREQ=WEEKLY;BYDAY=1MO", "FREQ=MONTHLY;BYDAY=MO,WE", "FREQ=DAILY;BYDAY=SU,MO,TU,WE,TH"}) {
            Ics.Imported r = read("SUMMARY:x", "DTSTART:20260614T090000", "RRULE:" + rule);
            assertEquals(rule, Repeat.ONCE, r.events.get(0).repeat);
            assertEquals(rule, 1, r.simplifiedRepeats);
        }
    }

    @Test public void skippedDatesCountAsASimplifiedRepeat() {
        Ics.Imported r = read("SUMMARY:x", "DTSTART:20260610T090000", "RRULE:FREQ=WEEKLY", "EXDATE:20260617T090000");
        assertEquals(Repeat.WEEKLY, r.events.get(0).repeat);
        assertEquals(1, r.simplifiedRepeats);
    }

    @Test public void yearsOutsideThePickersRangeAreUnreadable() {
        assertEquals(1, read("SUMMARY:x", "DTSTART;VALUE=DATE:00000101", "DTEND;VALUE=DATE:20260101").unreadable);
        assertEquals(1, read("SUMMARY:x", "DTSTART:30000101T090000").unreadable);
    }

    @Test public void garbageInputNeverCrashesAndImportsNothing() {
        String[] junk = {"", "\0\0\0\0", "not a calendar at all", "BEGIN:VEVENT", "BEGIN:VEVENT\r\nSUMMARY:x\r\n", "END:VEVENT\r\nEND:VEVENT",
                "BEGIN:VEVENT\r\nDTSTART:garbage\r\nEND:VEVENT", "BEGIN:VEVENT\r\nDTSTART:2026\r\nDTEND:\r\nEND:VEVENT", "BEGIN:VEVENT\r\nRRULE:FREQ=\r\nEND:VEVENT",
                " \r\n \r\n:\r\n;;;\r\n=\r\n"};
        for (String s : junk) {
            Ics.Imported r = Ics.read(s, ZoneId.of("UTC"));
            assertEquals("imported from: " + s, 0, r.events.size());
        }
    }

    @Test public void oddValuesAroundAValidStartNeverCrash() {
        for (String line : new String[] {"RRULE:FREQ=", "RRULE:FREQ=DAILY;COUNT=abc", "RRULE:;;;", "DTEND:", "DTEND:garbage", "DURATION:garbage", "EXDATE:", "EXDATE:garbage", "RECURRENCE-ID:", "SUMMARY:"}) {
            Ics.Imported r = Ics.read("BEGIN:VEVENT\r\nDTSTART:20260610T090000\r\n" + line + "\r\nEND:VEVENT", ZoneId.of("UTC"));
            assertTrue("kept or counted: " + line, r.events.size() + r.unreadable + r.skipped >= 1);
        }
    }

    @Test public void aLongTitleIsCutWhenImported() {
        StringBuilder t = new StringBuilder();
        for (int i = 0; i < 300; i++) t.append('א');
        assertEquals(Event.MAX_TITLE, read("SUMMARY:" + t, "DTSTART:20260610T090000").events.get(0).title.length());
    }

    /** Monday 8 pm in New York is Tuesday in Israel: the weekly repeat moves with it. */
    @Test public void theDaysOfAWeeklyRuleMoveWithTheDateWhenTheTimeZoneMovesIt() {
        Event one = read("SUMMARY:x", "DTSTART;TZID=America/New_York:20270104T200000", "RRULE:FREQ=WEEKLY;BYDAY=MO").events.get(0);
        assertEquals(java.time.LocalDate.of(2027, 1, 5), one.start);
        assertEquals(Repeat.WEEKLY, one.repeat);
        Event two = read("SUMMARY:x", "DTSTART;TZID=America/New_York:20270104T200000", "RRULE:FREQ=WEEKLY;BYDAY=MO,WE").events.get(0);
        assertEquals(Repeat.DAYS, two.repeat);
        assertEquals("Tuesday and Thursday", 1 << 2 | 1 << 4, two.days);
    }
}
