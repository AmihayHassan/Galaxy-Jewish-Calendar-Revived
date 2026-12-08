package com.galaxyjewishcalendar.revived.calendar;

/** Hebrew letter numbers (gematria) for days and years: 5 -> ה׳, 18 -> י״ח, 15 -> ט״ו. */
public final class Letters {
    private Letters() {}

    private static final int[] VALUE = {400, 300, 200, 100, 90, 80, 70, 60, 50, 40, 30, 20, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1};
    private static final String[] LETTER = {"ת", "ש", "ר", "ק", "צ", "פ", "ע", "ס", "נ", "מ", "ל", "כ", "י", "ט", "ח", "ז", "ו", "ה", "ד", "ג", "ב", "א"};

    public static String number(int n) {
        StringBuilder s = new StringBuilder();
        while (n >= 400) { s.append('ת'); n -= 400; }
        for (int i = 0; i < VALUE.length; i++) {
            if (VALUE[i] >= 400) continue;
            if (n % 100 == 15 && VALUE[i] < 100 && n < 100) { s.append("טו"); n = 0; break; }
            if (n % 100 == 16 && VALUE[i] < 100 && n < 100) { s.append("טז"); n = 0; break; }
            while (n >= VALUE[i]) { s.append(LETTER[i]); n -= VALUE[i]; }
        }
        String r = s.toString();
        return r.length() == 1 ? r + "׳" : r.substring(0, r.length() - 1) + "״" + r.substring(r.length() - 1);
    }
}
