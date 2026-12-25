package com.galaxyjewishcalendar.revived.calendar.learning;

import static com.galaxyjewishcalendar.revived.calendar.Letters.number;
import static com.galaxyjewishcalendar.revived.calendar.Letters.range;

import java.util.Arrays;

/**
 * A book split into parts (each with its own heading and numbering), and the Hebrew words for any stretch of it, such as
 * "הלכות לשון הרע כלל ד׳ סעיפים א׳–ג׳". Units (seifim) are counted from 0 across the whole book, in reading order.
 */
final class Book {
    /** A part: a flat list of numbered units, or chapters (kelalim, perakim) of several units each. */
    static final class Part {
        final String head, group, sep, one, many;
        final int[] numbers; // flat: the number printed for each unit, in reading order
        final int[] counts;  // chapters: the units in each chapter
        final int size;

        private Part(String head, String group, String sep, String one, String many, int[] numbers, int[] counts) {
            this.head = head; this.group = group; this.sep = sep; this.one = one; this.many = many;
            this.numbers = numbers; this.counts = counts;
            int n = numbers == null ? 0 : numbers.length;
            if (counts != null) n += Books.sum(counts);
            size = n;
        }

        String text(int from, int to) {
            if (group == null) return flat(from, to);
            int[] a = at(from), b = at(to);
            String start = head + " " + group + " " + number(a[0]);
            if (a[0] == b[0]) return start + sep + " " + (a[1] == b[1] ? one : many) + " " + range(a[1], b[1]);
            return start + " " + one + " " + number(a[1]) + " עד " + group + " " + number(b[0]) + " " + one + " " + number(b[1]);
        }

        /** The chapter and unit number (both from 1) of a unit of this part. */
        private int[] at(int unit) {
            int[] at = Books.walk(unit, c -> counts[c]);
            return new int[] {at[0] + 1, at[1] + 1};
        }

        /** The numbers as runs ("כח, לג–לד"), sorted: a stretch may take in units that are read out of order. */
        private String flat(int from, int to) {
            if (one == null) return head;
            int[] v = Arrays.copyOfRange(numbers, from, to + 1);
            Arrays.sort(v);
            StringBuilder runs = new StringBuilder();
            for (int i = 0, j; i < v.length; i = j + 1) {
                for (j = i; j + 1 < v.length && v[j + 1] == v[j] + 1; ) j++;
                runs.append(runs.length() == 0 ? "" : ", ").append(range(v[i], v[j]));
            }
            return head + " " + (v.length > 1 ? many : one) + " " + runs;
        }
    }

    /** Units numbered 1 to n, with the word for one and for several ({@code one == null}: the heading alone says it all). */
    static Part flat(String head, String one, String many, int... numbers) {
        return new Part(head, null, null, one, many, numbers, null);
    }

    /** The numbers 1 to n. */
    static int[] upTo(int n) {
        int[] v = new int[n];
        for (int i = 0; i < n; i++) v[i] = i + 1;
        return v;
    }

    /** Chapters of the given sizes; {@code sep} comes between the chapter and its units ("," or nothing). */
    static Part chapters(String head, String group, String sep, String one, String many, int... counts) {
        return new Part(head, group, sep, one, many, null, counts);
    }

    private final Part[] parts;

    Book(Part... parts) { this.parts = parts; }

    /** The words for units from..to (inclusive), which lie in one part. */
    String text(int from, int to) {
        int base = 0;
        for (Part p : parts) {
            if (from < base + p.size) return p.text(from - base, to - base);
            base += p.size;
        }
        throw new IllegalArgumentException("no unit " + from);
    }
}
