// Writes what the tests expect of the daily-learning cycles (app/src/test/resources/learning/expected.txt): the schedules
// come from @hebcal/learning (BSD-2-Clause, Copyright (c) 2026, hebcal), and the app works every cycle out itself in
// calendar/learning (no tables, no network). Run again after updating @hebcal/learning:
//
//   cd tools/learning && npm ci && npm run generate
//
// It also writes the BSD notice that ships in the app (assets/learning/NOTICE.txt) and in docs/licenses/.
import { HDate, Locale, gematriya } from '@hebcal/core';
import { greg2abs } from '@hebcal/hdate';
import * as L from '@hebcal/learning';
import { createHash } from 'node:crypto';
import fs from 'node:fs';


const OUT = new URL('../../app/src/main/assets/learning/', import.meta.url);
const TEST = new URL('../../app/src/test/resources/learning/', import.meta.url);
const EPOCH = greg2abs(new Date(1970, 0, 1)); // R.D. of 1 January 1970: R.D. minus this is Java's epoch day

const he = s => {
    const t = Locale.lookupTranslation(s, 'he-x-NoNikud') ?? Locale.lookupTranslation(s, 'he');
    if (!t) throw new Error(`no Hebrew name for ${s}`);
    return t;
};
const g = n => {
    const v = Number(n);
    if (!Number.isInteger(v) || v <= 0) throw new Error(`not a number: ${n}`);
    return gematriya(v);
};
const same = (a, b) => b === undefined || String(a) === String(b);
const range = (a, b) => (same(a, b) ? g(a) : `${g(a)}–${g(b)}`);
/** "סעיף ה׳" or "סעיפים ה׳–ז׳": the word follows the number of items. */
const items = (one, many, a, b) => `${same(a, b) ? one : many} ${range(a, b)}`;

// ---------- the Hebrew wording of each schedule ----------
const daf = r => `${he(r.name)} ${g(r.blatt)}`;

const amud = r => `${he(r.name)} ${g(r.amud)} ע״${r.side === 'a' ? 'א' : 'ב'}`;

function mishna(pair) {
    const [a, b] = pair;
    const [ca, ma] = a.v.split(':');
    const [cb, mb] = b.v.split(':');
    if (a.k === b.k && ca === cb) return `${he(a.k)} פרק ${g(ca)}, משניות ${range(ma, mb)}`;
    const second = a.k === b.k ? `פרק ${g(cb)} משנה ${g(mb)}` : `${he(b.k)} פרק ${g(cb)} משנה ${g(mb)}`;
    return `${he(a.k)} פרק ${g(ca)} משנה ${g(ma)} עד ${second}`;
}

const chapter = r => `${he(r.k)} פרק ${g(r.v)}`;

/**
 * A Rambam reading as a range. Most are chapters (a number, or "8-9"). The first days of the cycle read the introduction:
 * "Transmission of the Oral Law" and the two lists of mitzvot are counted in items, and the overview of the work as
 * "book:item" ("1:1-4:8" is books 1 to 4).
 */
const RAMBAM_ITEMS = new Set(['Transmission of the Oral Law', 'Positive Mitzvot', 'Negative Mitzvot']);
const RAMBAM_BOOKS = 'Overview of Mishneh Torah Contents';
function rambamPart(r) {
    const [a, b] = String(r.perek).split('-');
    const num = x => Number(String(x).split(':')[0]);
    return { name: r.name, from: num(a), to: num(b ?? a) };
}
function rambamText(x) {
    if (x.name === RAMBAM_BOOKS) return `${he(x.name)}, ספרים ${range(x.from, x.to)}`;
    if (RAMBAM_ITEMS.has(x.name)) return `${he(x.name)} ${range(x.from, x.to)}`;
    return `${he(x.name)} ${x.from === x.to ? 'פרק' : 'פרקים'} ${range(x.from, x.to)}`;
}

const rambam1 = r => rambamText(rambamPart(r));

function rambam3(list) {
    const groups = [];
    for (const r of list) {
        const x = rambamPart(r);
        const last = groups[groups.length - 1];
        if (last && last.name === x.name && last.to + 1 === x.from) last.to = x.to;
        else groups.push(x);
    }
    return groups.map(rambamText).join('; ');
}

/** "1.4" (or 1.4) is kelal 1 seif 4; the source keeps "2.10" as a string so the 10 survives. */
function kelalSeif(v) {
    const [k, s] = String(v).split('.');
    return { k: Number(k), s: s === undefined ? undefined : Number(s) };
}

const CC_PART = { HilchosLH: 'הלכות לשון הרע', HilchosRechilus: 'הלכות רכילות' };
function chofetzChaim(r) {
    switch (r.k) {
        case 'Hakdamah': return `הקדמה, ${Array.isArray(r.e) ? `קטעים ${ccRange(r.b, r.e)}` : items('קטע', 'קטעים', r.b, r.e)}`;
        case 'Psichah': return `פתיחה, ${items('קטע', 'קטעים', r.b, r.e)}`;
        case 'Lavin': return `פתיחה, לאוין ${ccRange(r.b, r.e)}`;
        case 'Asin': return `פתיחה, עשין ${ccRange(r.b, r.e)}`;
        case 'Arurin': return 'פתיחה, ארורין';
        case 'Tziyurim': return `הלכות רכילות, ציורים ${ccRange(r.b, r.e)}`;
        case 'HilchosLH':
        case 'HilchosRechilus': {
            const a = kelalSeif(r.b);
            const name = CC_PART[r.k];
            if (r.e === undefined) return `${name} כלל ${g(a.k)} סעיף ${g(a.s)}`;
            const b = kelalSeif(r.e);
            if (b.s === undefined) throw new Error(`unexpected end ${JSON.stringify(r)}`);
            if (a.k === b.k) return `${name} כלל ${g(a.k)} ${items('סעיף', 'סעיפים', a.s, b.s)}`;
            return `${name} כלל ${g(a.k)} סעיף ${g(a.s)} עד כלל ${g(b.k)} סעיף ${g(b.s)}`;
        }
        default: throw new Error(`unknown Chofetz Chaim part ${JSON.stringify(r)}`);
    }
}
function ccRange(b, e) {
    if (Array.isArray(e)) return `${g(b)}, ${range(e[0], e[1])}`;
    return range(b, e);
}

const TANYA_BOOK = {
    'Likkutei Amarim': ['לקוטי אמרים', 'פרק'],
    'Shaar HaYichud VehaEmunah': ['שער היחוד והאמונה', 'פרק'],
    'Iggeret HaTeshuvah': ['אגרת התשובה', 'פרק'],
    'Iggeret HaKodesh': ['אגרת הקודש', 'סימן'],
    'Kuntres Acharon': ['קונטרס אחרון', 'סימן'],
};
const TANYA_SECTION = { 'Title Page': 'שער הספר', Approbation: 'הסכמות', "Compiler's Foreword": 'הקדמת המלקט', 'Chinukh Katan': 'חינוך קטן' };
function tanya(r) {
    const [book, unit] = TANYA_BOOK[r.book] ?? [];
    if (!book) throw new Error(`unknown Tanya book ${JSON.stringify(r)}`);
    if (r.section) {
        const s = TANYA_SECTION[r.section];
        if (!s) throw new Error(`unknown Tanya section ${JSON.stringify(r)}`);
        return `${book}, ${s}`;
    }
    return `${book} ${unit} ${g(r.chap ?? r.verse)}`;
}

function psalms([a, b]) {
    if (typeof a === 'number') return a === b ? `תהילים פרק ${g(a)}` : `תהילים ${range(a, b)}`;
    const [ca, va] = a.split(':');
    const [cb, vb] = b.split(':');
    if (ca !== cb) throw new Error(`unexpected psalms ${a}-${b}`);
    return `תהילים ${g(ca)}, פסוקים ${range(va, vb)}`;
}

const SHM_TEXT = {
    'Maimonides’ Introduction to Sefer Hamitzvot': 'הקדמת הרמב״ם לספר המצוות',
    'Principle 1-3': 'שורשים א׳–ג׳',
    'Principle 4-9': 'שורשים ד׳–ט׳',
    'Principle 10-14': 'שורשים י׳–י״ד',
    'Nusach HaTefila': 'נוסח התפילה',
    'Order of Prayer': 'סדר התפילות',
    'Text of the Haggadah': 'נוסח ההגדה',
    'Laws of Megillah and Chanukah Chapters 1-2': 'הלכות מגילה וחנוכה פרקים א׳–ב׳',
    'Laws of Megillah and Chanukah Chapters 3-4': 'הלכות מגילה וחנוכה פרקים ג׳–ד׳',
};
function seferHaMitzvot(r) {
    const parts = [];
    for (const t of r.reading.split(', ')) {
        const m = /^([PN])(\d+)$/.exec(t);
        const kind = m ? (m[1] === 'P' ? 'מצוות עשה' : 'מצוות לא תעשה') : null;
        const last = parts[parts.length - 1];
        if (m && last && last.kind === kind) last.items.push(g(m[2]));
        else if (m) parts.push({ kind, items: [g(m[2])] });
        else if (SHM_TEXT[t]) parts.push({ text: SHM_TEXT[t] });
        else throw new Error(`unknown Sefer HaMitzvot entry ${t}`);
    }
    return parts.map(p => (p.text ? p.text : `${p.kind} ${p.items.join(', ')}`)).join('; ');
}

const SHL_GATE = {
    Hakdamah: 'הקדמה',
    'Shar Hazechira': 'שער הזכירה',
    'Shar Hatorah': 'שער התורה',
    'Shar Hatvuna': 'שער התבונה',
    'Chasimas Hasefer': 'חתימת הספר',
};
function shemiratHaLashon(r) {
    const book = `חלק ${g(r.bk)}`;
    if (r.k === 'x' || r.k === undefined) return `${book}, ${chapRange(r.b, r.e)}`;
    const gate = SHL_GATE[r.k];
    if (!gate) throw new Error(`unknown Shemirat HaLashon gate ${JSON.stringify(r)}`);
    if (r.k === 'Hakdamah') {
        return r.b === undefined ? `${book}, ${gate}` : `${book}, ${gate}, ${items('קטע', 'קטעים', r.b, r.e)}`;
    }
    return `${book}, ${gate}, ${chapRange(r.b, r.e)}`;
}
/** "3.1"-"3.2": chapter 3, passages 1-2; across chapters: "פרק ג׳ קטע ה׳ עד פרק ד׳ קטע ב׳". */
function chapRange(b, e) {
    const note = /^(\d+)\.Footnote_in_(\d+)$/.exec(String(b)); // one day reads a long footnote on its own
    if (note && String(e ?? b) === String(b)) return `פרק ${g(note[1])}, ההערה שבקטע ${g(note[2])}`;
    const a = kelalSeif(b);
    if (a.s === undefined) return items('פרק', 'פרקים', a.k, e === undefined ? undefined : kelalSeif(e).k);
    if (e === undefined) return `פרק ${g(a.k)}, קטע ${g(a.s)}`;
    const z = kelalSeif(e);
    if (z.s === undefined) throw new Error(`unexpected end ${b}-${e}`);
    if (a.k === z.k) return `פרק ${g(a.k)}, ${items('קטע', 'קטעים', a.s, z.s)}`;
    return `פרק ${g(a.k)} קטע ${g(a.s)} עד פרק ${g(z.k)} קטע ${g(z.s)}`;
}

function arukh(r) {
    const part = he(r.k);
    const [b, e] = String(r.v).split('-');
    const [sa, ka] = b.split('.');
    if (e === undefined) return ka === undefined ? `${part} סימן ${g(sa)}` : `${part} סימן ${g(sa)} סעיף ${g(ka)}`;
    if (!e.includes('.')) {
        if (ka === undefined) return `${part} ${items('סימן', 'סימנים', sa, e)}`;
        return `${part} סימן ${g(sa)} ${items('סעיף', 'סעיפים', ka, e)}`;
    }
    const [sb, kb] = e.split('.');
    if (ka === undefined) return `${part} סימן ${g(sa)} עד סימן ${g(sb)} סעיף ${g(kb)}`;
    return `${part} סימן ${g(sa)} סעיף ${g(ka)} עד סימן ${g(sb)} סעיף ${g(kb)}`;
}

// ---------- the schedules ----------
const mishnaIndex = new L.MishnaYomiIndex();
const nachIndex = new L.NachYomiIndex();
/** The first day a schedule has a reading: from a few days before the given date, the first one the library accepts. */
function startOf(d, fn) {
    for (let a = greg2abs(d) - 3; a < greg2abs(d) + 4; a++) {
        try { fn(new HDate(a)); return a; } catch { /* before the start */ }
    }
    throw new Error(`no start near ${d}`);
}

/** id: file name and the key the app stores; label: what the app shows; fn: hebcal reading to Hebrew, or null for "none today". */
const SCHEDULES = [
    { id: 'bavli', start: greg2abs(new Date(1923, 8, 11)), fn: h => daf(new L.DafYomi(h)) },
    { id: 'yerushalmi', start: L.vilna.startAbs, fn: h => { const r = L.yerushalmiYomi(h, L.vilna); return r ? daf(r) : null; } },
    { id: 'yerushalmi_oz', start: L.schottenstein.startAbs, fn: h => daf(L.yerushalmiYomi(h, L.schottenstein)) },
    { id: 'amud', start: L.dirshuAmudYomiStart, fn: h => amud(L.calculateDirshuAmud(h)) },
    { id: 'mishna', start: L.mishnaYomiStart, fn: h => mishna(mishnaIndex.lookup(h)) },
    { id: 'perek', start: L.perekYomiStart, fn: h => chapter(L.perekYomi(h)) },
    { id: 'nach', start: L.nachYomiStart, fn: h => chapter(nachIndex.lookup(h)) },
    { id: 'rambam1', start: startOf(new Date(1984, 3, 29), L.dailyRambam1), fn: h => rambam1(L.dailyRambam1(h)) },
    { id: 'rambam3', start: startOf(new Date(1984, 3, 29), L.dailyRambam3), fn: h => rambam3(L.dailyRambam3(h)) },
    { id: 'sefer_hamitzvot', start: startOf(new Date(1984, 3, 29), L.seferHaMitzvot), fn: h => seferHaMitzvot(L.seferHaMitzvot(h)) },
    { id: 'chofetz_chaim', fn: h => chofetzChaim(L.chofetzChaim(h)) },
    { id: 'shemirat_halashon', fn: h => shemiratHaLashon(L.shemiratHaLashon(h)) },
    { id: 'tanya', fn: h => tanya(L.tanyaYomi(h)) },
    { id: 'tehillim', fn: h => psalms(L.dailyPsalms(h)) },
    { id: 'arukh_hashulchan', start: startOf(new Date(2020, 4, 28), L.arukhHaShulchanYomi), fn: h => arukh(L.arukhHaShulchanYomi(h)) },
];

const reading = (s, abs) => s.fn(new HDate(abs));

fs.mkdirSync(OUT, { recursive: true });
fs.mkdirSync(TEST, { recursive: true });
// BSD-2-Clause: the notice travels with the app and with the source
const notice = 'The daily-learning schedules in this app (calendar/learning) follow @hebcal/learning:\n\n'
    + fs.readFileSync(new URL('node_modules/@hebcal/learning/LICENSE', import.meta.url), 'utf8');
fs.writeFileSync(new URL('NOTICE.txt', OUT), notice);
fs.mkdirSync(new URL('../../docs/licenses/', import.meta.url), { recursive: true });
fs.writeFileSync(new URL('../../docs/licenses/hebcal-learning.txt', import.meta.url), notice);
// ---------- what the tests expect ----------
// For each schedule: the SHA-256 of every day's reading from the day it began (or 1 January 1900, for the schedules that
// follow the Hebrew date) to 31 December 2400, one line per day, empty where there is none (Yom Kippur and Tisha B'Av in
// the Vilna Yerushalmi). Days before a schedule began are not checked. Then readable samples, to find a slip quickly.
const from = greg2abs(new Date(1900, 0, 1)), to = greg2abs(new Date(2400, 11, 31));
const first = s => Math.max(from, s.start ?? from);
const out = ['# generated by tools/learning/generate.mjs; checked by LearningOracle'];
for (const s of SCHEDULES) {
    const h = createHash('sha256');
    for (let a = first(s); a <= to; a++) h.update((reading(s, a) ?? '') + '\n');
    out.push(`sha256 ${s.id} ${first(s) - EPOCH} ${to - EPOCH} ${h.digest('hex')}`);
}
for (let a = from; a <= to; a += 331) {
    for (const s of SCHEDULES) if (a >= first(s)) out.push(`day ${a - EPOCH} ${s.id}\t${reading(s, a) ?? ''}`);
}
fs.writeFileSync(new URL('expected.txt', TEST), out.join('\n') + '\n');
console.log('expected.txt', out.length, 'lines');
