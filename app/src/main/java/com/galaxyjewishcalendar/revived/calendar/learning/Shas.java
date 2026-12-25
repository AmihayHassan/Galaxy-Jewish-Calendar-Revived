package com.galaxyjewishcalendar.revived.calendar.learning;

/** The Talmud's tractates, as the daily cycles count them: Hebrew names (spelled as hebcal spells them) and last dapim. */
final class Shas {
    private Shas() {}

    // The Bavli in Daf Yomi order, and the last daf of each (the cycle counts from daf 2), from hebcal's bavli.json (@hebcal/learning, BSD-2-Clause).
    static final String[] BAVLI = {
        "ברכות", "שבת", "עירובין", "פסחים", "שקלים", "יומא", "סוכה", "ביצה", "ראש השנה", "תענית",
        "מגילה", "מועד קטן", "חגיגה", "יבמות", "כתובות", "נדרים", "נזיר", "סוטה", "גיטין", "קידושין",
        "בבא קמא", "בבא מציעא", "בבא בתרא", "סנהדרין", "מכות", "שבועות", "עבודה זרה", "הוריות", "זבחים", "מנחות",
        "חולין", "בכורות", "ערכין", "תמורה", "כריתות", "מעילה", "קינים", "תמיד", "מדות", "נדה"};
    static final int[] BAVLI_LAST = {
        64, 157, 105, 121, 22, 88, 56, 40, 35, 31, 32, 29, 27, 122, 112, 91, 66, 49, 90, 82,
        119, 119, 176, 113, 24, 49, 76, 14, 120, 110, 142, 61, 34, 34, 28, 22, 4, 9, 5, 73};

    // The Yerushalmi in the Vilna edition's order, and its dapim, from `vilna` in hebcal's yerushalmiBase.js.
    static final String[] YERUSHALMI = {
        "ברכות", "פאה", "דמאי", "כלאים", "שביעית", "תרומות", "מעשרות", "מעשר שני", "חלה", "ערלה",
        "ביכורים", "שבת", "עירובין", "פסחים", "ביצה", "ראש השנה", "יומא", "סוכה", "תענית", "שקלים",
        "מגילה", "חגיגה", "מועד קטן", "יבמות", "כתובות", "סוטה", "נדרים", "נזיר", "גיטין", "קידושין",
        "בבא קמא", "בבא מציעא", "בבא בתרא", "שבועות", "מכות", "סנהדרין", "עבודה זרה", "הוריות", "נדה"};
    static final int[] YERUSHALMI_DAPIM = {
        68, 37, 34, 44, 31, 59, 26, 33, 28, 20, 13, 92, 65, 71, 22, 22, 42, 26, 26, 33,
        34, 22, 19, 85, 72, 47, 40, 47, 54, 48, 44, 37, 34, 44, 9, 57, 37, 19, 13};
}
