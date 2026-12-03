package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class TimeTypingTest {
    @Test public void hourFirstDigit() {
        assertEquals("0", TimeTyping.next("", '0', 23));
        assertEquals("1", TimeTyping.next("", '1', 23));
        assertEquals("2", TimeTyping.next("", '2', 23));
        assertEquals("03", TimeTyping.next("", '3', 23));
        assertEquals("09", TimeTyping.next("", '9', 23));
    }

    @Test public void hourSecondDigit() {
        assertEquals("19", TimeTyping.next("1", '9', 23));
        assertEquals("23", TimeTyping.next("2", '3', 23));
        assertNull(TimeTyping.next("2", '4', 23));
        assertEquals("07", TimeTyping.next("0", '7', 23));
    }

    @Test public void impossibleHourSeventySixIsNeverTyped() {
        assertEquals("07", TimeTyping.next("", '7', 23)); // 7 -> "07", complete
        assertNull(TimeTyping.next("07", '6', 23));       // third digit ignored
    }

    @Test public void minuteRules() {
        assertEquals("5", TimeTyping.next("", '5', 59));
        assertEquals("06", TimeTyping.next("", '6', 59));
        assertEquals("59", TimeTyping.next("5", '9', 59));
        assertEquals("00", TimeTyping.next("0", '0', 59));
        assertNull(TimeTyping.next("6", '0', 59)); // "6" cannot exist, but would exceed 59
    }

    @Test public void nonDigitsAndFullFieldAreRejected() {
        assertNull(TimeTyping.next("", ':', 23));
        assertNull(TimeTyping.next("", 'a', 59));
        assertNull(TimeTyping.next("12", '3', 23));
    }

    @Test public void pasteIsCheckedCharByChar() {
        assertEquals("12", TimeTyping.insert("", "12", 23));
        assertNull(TimeTyping.insert("", "76", 23)); // 7 -> "07", then 6 is a third digit
        assertEquals("", TimeTyping.insert("", "", 23));
    }
}
