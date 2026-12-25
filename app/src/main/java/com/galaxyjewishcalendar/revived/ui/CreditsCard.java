package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.text.BidiFormatter;
import android.text.TextDirectionHeuristics;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.update.UpdateCheck;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The credit card at the bottom of Settings: who made the app first, who helped since, the licences and the source.
 * It is the original author's credit, so a fork that changes the app still shows where it came from.
 *
 * DO NOT REMOVE, HIDE, SHRINK OR REBRAND THE AUTHOR BLOCK OR THE CONTRIBUTORS' NAMES. The licence requires it (NOTICE, GPL-3.0 section 7(b)), AGENTS.md orders agents to
 * refuse, and AuthorCreditTest fails without it. Credits for other people go in {@link #CONTRIBUTORS}, never in place of the author.
 */
final class CreditsCard {
    private CreditsCard() {}

    /** A person shown as a circle with initials, linking to their GitHub profile. */
    static final class Person {
        final String name, login, letters;
        Person(String name, String login) { this(name, login, initials(name)); }
        Person(String name, String login, String letters) { this.name = name; this.login = login; this.letters = letters; }
        String url() { return "https://github.com/" + login; }
    }

    /** The initials stay in English (the picture's fallback), the name is shown in Hebrew. */
    static final Person OWNER = new Person("עמיחי חסן", "AmihayHassan", "AH");
    /** Only the maintainer adds names (NOTICE), and only with the person's own yes. Each is a circle with an initial; the GitHub picture replaces it when it can be loaded. */
    static final List<Person> CONTRIBUTORS = Collections.singletonList(new Person("magenenay-lab", "magenenay-lab"));

    /**
     * A modified edition published by someone else (a company, a business edition). It is NOT a contributor to the original project: it never goes in
     * {@link #CONTRIBUTORS}. The original has none ({@link #EDITION} is null); a fork sets it and gets its own card above the author's (see {@link #editionCard}).
     */
    static final class Edition {
        /** A link of the edition: an icon, a label and an address. */
        static final class Link {
            final int icon;
            final String label, url;
            Link(int icon, String label, String url) { this.icon = icon; this.label = label; this.url = url; }
        }
        /** Draws the body of the card: the edition's own design, whatever it likes. Put the rows as direct children of one layout: past {@link #COLLAPSE_DP} whole rows are folded behind "הצג עוד". */
        final java.util.function.Function<Context, View> body;
        Edition(java.util.function.Function<Context, View> body) { this.body = body; }

        /** The ready-made design: logos on a white plate, a name, a line of text and link rows. */
        static Edition standard(String name, String text, int[] logos, List<Link> links) {
            return new Edition(ctx -> standardBody(ctx, name, text, logos, links));
        }
    }

    static final Edition EDITION = null;

    /**
     * An edition's body taller than this (about two screens) is collapsed: whole rows up to this height, then a "הצג עוד" row that opens the rest. So the
     * original author's credit, always the last section, is never more than about two screens below the edition's section.
     */
    static final int COLLAPSE_DP = 1500;

    private static final int PER_ROW = 3, CIRCLE_DP = 56, TOUCH_SLOP_DP = 4, OWNER_DP = 64, INITIALS_BG = 0xFF0B1530;

    /** A library the app uses, with the licence it comes under and what it is used for. */
    private static final class Library {
        final int icon;
        final String name, licence, use, url;
        final String[] texts; // shown in this order (app/build.gradle packs them)
        Library(int icon, String name, String licence, String use, String url, String... texts) { this.icon = icon; this.name = name; this.licence = licence; this.use = use; this.url = url; this.texts = texts; }
        /** The licence, then what it is used for when that is worth saying. */
        String summary() { return use.isEmpty() ? licence : licence + " · " + use; }
    }

    private static final Library[] LIBRARIES = {
        new Library(R.drawable.ic_license, "רישיון האפליקציה", "GPL-3.0", "", UpdateCheck.repoUrl(), "NOTICE", "LICENSE"),
        new Library(R.drawable.ic_calculator, "KosherJava", "LGPL-2.1", "חישוב זמני היום", "https://github.com/KosherJava/zmanim", "lgpl-2.1.txt"),
        new Library(R.drawable.ic_library, "hebcal", "BSD-2-Clause", "מחזורי הלימוד היומי", "https://github.com/hebcal/hebcal-learning", "hebcal-learning.txt"),
        new Library(R.drawable.ic_shapes, "Lucide", "ISC", "אייקונים", "https://github.com/lucide-icons/lucide", "lucide.txt"),
        new Library(R.drawable.ic_shapes, "Feather", "MIT", "אייקונים", "https://github.com/feathericons/feather", "feather.txt"), // the GitHub mark
    };

    /** {@code sheet} shows the full lists: the libraries, and all the other contributors when there are more than fit on the card. */
    static LinearLayout build(Context ctx, List<Person> others, Sheet sheet) {
        LinearLayout card = Widgets.card(ctx, 16);
        card.addView(Widgets.cardTitle(ctx, "פותח במקור על ידי", 8)); // room below, so the press highlight of the author row does not touch the title
        card.addView(owner(ctx));
        if (!others.isEmpty()) {
            card.addView(Widgets.divider(ctx));
            card.addView(Widgets.cardTitle(ctx, "תורמים לגרסת המקור", 12));
            card.addView(circles(ctx, others, sheet));
        }
        card.addView(Widgets.divider(ctx));
        View libs = Widgets.linkRow(ctx, R.drawable.ic_info, "ספריות ורישיונות", null, () -> showLibraries(ctx, sheet), Widgets.chevron(ctx));
        card.addView(libs);
        card.addView(Widgets.divider(ctx));
        card.addView(link(ctx, R.drawable.ic_github, "קוד המקור זמין באתר GitHub", "קוד פתוח. ניתן לדווח על תקלות ולהציע שיפורים", UpdateCheck.repoUrl()));
        return card;
    }

    /** The sheet that lists each library with its licence, one row each; a row shows that licence in full. */
    static void showLibraries(Context ctx, Sheet sheet) {
        LinearLayout b = sheet.body();
        b.removeAllViews();
        TextView t = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        t.setText("ספריות ורישיונות");
        Ui.heading(t);
        t.setPadding(0, Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 8));
        b.addView(t);
        for (Library l : LIBRARIES) {
            LinearLayout row = Widgets.linkRow(ctx, l.icon, l.name, l.summary(), () -> sheet.replace(() -> showLicence(ctx, sheet, l)), Widgets.chevron(ctx));
            row.setContentDescription(l.name + ", רישיון " + l.summary().replace(" · ", ", "));
            b.addView(Widgets.bleed(row, 16)); // the press highlight reaches past the content, which stays in line with the title (see DESIGN.md)
        }
        sheet.showCloseButton();
        sheet.show();
    }

    /** One library's licence in full, with the link to its source at the top; the arrow and the phone's Back return to the list. */
    private static void showLicence(Context ctx, Sheet sheet, Library l) {
        LinearLayout b = sheet.body();
        b.removeAllViews();
        sheet.scrollBodyTo(0);
        Runnable back = () -> sheet.replace(() -> showLibraries(ctx, sheet));
        TopBar bar = new TopBar(ctx, R.drawable.ic_back, "חזרה לרשימה", back, false);
        bar.setTitle(l.name);
        bar.setLayoutParams(TopBar.cardSize(ctx));
        sheet.headerBar(bar);
        sheet.setBack(back);
        b.addView(Widgets.bleed(link(ctx, R.drawable.ic_github, "קוד המקור ב־GitHub", null, l.url), 16));
        b.addView(Widgets.divider(ctx));
        TextView text = Widgets.text(ctx, Type.SMALL, Colors.ON_SURFACE, Typeface.DEFAULT);
        text.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // the licences are in English
        StringBuilder all = new StringBuilder();
        for (String file : l.texts) all.append(all.length() == 0 ? "" : "\n\n———\n\n").append(licenceText(ctx, file));
        text.setText(all);
        text.setPadding(0, Ui.dpi(ctx, 12), 0, 0);
        b.addView(text);
        sheet.showCloseButton();
        sheet.show();
    }

    /** The text as packed into the app (app/build.gradle), with the file's fixed-width line breaks undone so it reads well on a phone. */
    private static String licenceText(Context ctx, String file) {
        try (java.util.Scanner s = new java.util.Scanner(ctx.getAssets().open("licenses/" + file), "UTF-8")) {
            return s.useDelimiter("\\A").next().replace("\r", "")
                    .replaceAll("(?m)^( {5,}\\S.*)\n(?= {1,4}\\S)", "$1\n\n") // the text after a list (NOTICE) is its own paragraph
                    .replaceAll("(?m)^[ \t\f]+", "").replaceAll("(?<=[^\n])\n(?!\n|[a-z][.)] |Copyright )", " ");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e); // packed by the build; CreditsCardTest opens each one
        }
    }

    /**
     * The card of a modified edition, placed first, above the original author's card. Its heading and tag are fixed here, so an edition cannot present
     * itself as the original or as a contributor; the body below them is the edition's own design ({@link Edition#body}), folded past {@link #COLLAPSE_DP}.
     */
    static LinearLayout editionCard(Context ctx, Edition e) {
        LinearLayout card = Widgets.card(ctx, 16);
        LinearLayout head = Widgets.row(ctx);
        // padded below as well as above, so the tag, centred in the row, sits level with the heading text
        head.addView(Widgets.cardTitle(ctx, "מופץ על ידי", 14), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView tag = Widgets.text(ctx, Type.SMALL, Colors.ON_SURFACE, Typeface.DEFAULT);
        tag.setText("גרסה מותאמת");
        tag.setPadding(Ui.dpi(ctx, 10), Ui.dpi(ctx, 3), Ui.dpi(ctx, 10), Ui.dpi(ctx, 3));
        tag.setBackground(Ui.round(ctx, Colors.SURFACE_CONTAINER_HIGHEST, 10));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.setMargins(Ui.dpi(ctx, 16), 0, Ui.dpi(ctx, 16), 0); // the end of the row: the top left corner
        head.addView(tag, tp);
        card.addView(head);
        View content = e.body.apply(ctx);
        card.addView(content);
        collapseIfTall(ctx, card, content);
        return card;
    }

    /** A body taller than {@link #COLLAPSE_DP} keeps whole rows up to it and folds the rest behind a "הצג עוד" row; a warning is logged, so the developer is told. */
    private static void collapseIfTall(Context ctx, LinearLayout card, View content) {
        int max = Ui.dpi(ctx, COLLAPSE_DP), spare = Ui.dpi(ctx, 56);
        int width = View.MeasureSpec.makeMeasureSpec(ctx.getResources().getDisplayMetrics().widthPixels - 2 * Ui.dpi(ctx, 16), View.MeasureSpec.EXACTLY);
        int free = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        content.measure(width, free);
        if (content.getMeasuredHeight() <= max) return;
        if (!(content instanceof ViewGroup) || ((ViewGroup) content).getChildCount() < 2) {
            Log.w("CreditsCard", "The edition's body is taller than " + COLLAPSE_DP + " dp but is not a layout of rows, so it cannot be folded");
            return;
        }
        ViewGroup rows = (ViewGroup) content;
        List<View> folded = new ArrayList<>();
        int used = 0;
        for (int k = 0; k < rows.getChildCount(); k++) {
            View row = rows.getChildAt(k); // already measured by its parent above, with its own layout params
            used += row.getMeasuredHeight();
            if (k > 0 && used > max - spare) folded.add(row);
        }
        Log.w("CreditsCard", "The edition's body is taller than " + COLLAPSE_DP + " dp: " + folded.size() + " rows are folded behind \"הצג עוד\". Shorten it or accept that");
        for (View row : folded) row.setVisibility(View.GONE);
        TextView more = Widgets.text(ctx, Type.BODY, Colors.PRIMARY, Widgets.bold());
        more.setText("הצג עוד");
        more.setGravity(Gravity.CENTER);
        more.setMinHeight(Ui.dpi(ctx, 56));
        more.setBackground(Ui.ripple(ctx, 0x00000000, 12));
        more.setClickable(true);
        more.setOnClickListener(v -> {
            for (View row : folded) row.setVisibility(View.VISIBLE);
            card.removeView(more);
        });
        card.addView(more);
    }

    private static LinearLayout standardBody(Context ctx, String name, String text, int[] logos, List<Edition.Link> links) {
        LinearLayout body = Widgets.column(ctx);
        if (logos.length > 0) {
            LinearLayout plate = Widgets.row(ctx); // logos are drawn for a white background
            plate.setGravity(Gravity.CENTER);
            plate.setBackground(Ui.round(ctx, 0xFFFFFFFF, 12));
            plate.setPadding(Ui.dpi(ctx, 12), Ui.dpi(ctx, 10), Ui.dpi(ctx, 12), Ui.dpi(ctx, 10));
            for (int logo : logos) {
                ImageView v = new ImageView(ctx);
                v.setImageResource(logo);
                v.setAdjustViewBounds(true);
                v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); // the name below says who it is
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dpi(ctx, 64));
                lp.setMargins(Ui.dpi(ctx, 14), 0, Ui.dpi(ctx, 14), 0);
                plate.addView(v, lp);
            }
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            pp.setMargins(Ui.dpi(ctx, 16), 0, Ui.dpi(ctx, 16), 0);
            body.addView(plate, pp);
        }
        TextView title = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Widgets.bold());
        title.setText(name);
        title.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, logos.length > 0 ? 12 : 0), Ui.dpi(ctx, 16), 0);
        body.addView(title);
        TextView line = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        line.setText(text);
        line.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 4), Ui.dpi(ctx, 16), Ui.dpi(ctx, 12));
        body.addView(line);
        for (Edition.Link l : links) {
            body.addView(Widgets.divider(ctx));
            body.addView(link(ctx, l.icon, l.label, null, l.url));
        }
        return body;
    }

    /** The installed version, small and quiet under the card: it tells which build is running, for bug reports. */
    static TextView versionLine(Context ctx) {
        String v = "?";
        try { v = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException ignored) { /* shows "?" */ }
        TextView t = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        // the number is its own left-to-right run, so "0.2.2-beta" keeps its order in the right-to-left line
        t.setText("גרסה " + ltr(v));
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 16), Ui.dpi(ctx, 16), Ui.dpi(ctx, 12));
        return t;
    }

    private static String ltr(String s) { return BidiFormatter.getInstance(true).unicodeWrap(s, TextDirectionHeuristics.LTR); }

    /** The author as one row: picture at the start (right), name and address beside it, a leaving-the-app arrow at the end. One target that opens their profile. */
    private static View owner(Context ctx) {
        LinearLayout b = Widgets.row(ctx);
        b.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 8), Ui.dpi(ctx, 16), Ui.dpi(ctx, 16));
        b.setBackground(Ui.ripple(ctx, 0x00000000, 16));
        b.setClickable(true);
        b.setOnClickListener(v -> Ui.openUrl(ctx, OWNER.url()));
        b.setContentDescription(profileLabel(OWNER));

        b.addView(avatar(ctx, OWNER, OWNER_DP, Type.XLARGE), new LinearLayout.LayoutParams(Ui.dpi(ctx, OWNER_DP), Ui.dpi(ctx, OWNER_DP)));

        LinearLayout texts = Widgets.column(ctx);
        texts.setPadding(0, 0, Ui.dpi(ctx, 16), 0); // right = start (the screen is always right to left)
        TextView name = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Widgets.bold());
        name.setText(OWNER.name);
        texts.addView(name);
        TextView url = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        url.setTextDirection(View.TEXT_DIRECTION_RTL); // a Latin address still starts on the right, under the name
        url.setText(ltr("github.com/" + OWNER.login));
        texts.addView(url);
        b.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        b.addView(Widgets.icon(ctx, R.drawable.ic_external, Colors.ON_SURFACE_DIM, 24)); // says it leaves the app
        for (int i = 0; i < b.getChildCount(); i++) b.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return b;
    }

    /** Two rows of circles at most (three to a row; two at a large font, so the names stay whole). */
    private static int perRow(Context ctx) { return ctx.getResources().getConfiguration().fontScale >= 1.3f ? 2 : PER_ROW; }

    /**
     * The others as equal circles with their names, each row spread evenly (a row with fewer has them in the middle). Up to two rows are shown;
     * with more people the last place is a "+N" count and a row below opens the sheet with everyone.
     */
    private static View circles(Context ctx, List<Person> people, Sheet sheet) {
        List<Person> valid = new ArrayList<>();
        for (Person p : people) if (p.login.matches("[A-Za-z0-9-]+")) valid.add(p); // the login goes into a URL
        int fit = 2 * perRow(ctx), shown = valid.size() > fit ? fit - 1 : valid.size();
        LinearLayout all = new LinearLayout(ctx);
        all.setOrientation(LinearLayout.VERTICAL);
        all.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 4), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8));
        LinearLayout row = null;
        int cells = valid.size() > fit ? fit : valid.size();
        for (int i = 0; i < cells; i++) {
            if (i % perRow(ctx) == 0) {
                row = Widgets.row(ctx);
                row.setGravity(Gravity.TOP);
                all.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            }
            row.addView(i < shown ? person(ctx, valid.get(i)) : more(ctx, valid.size() - shown, () -> showContributors(ctx, sheet, valid)), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        }
        if (valid.size() > fit) {
            View link = Widgets.linkRow(ctx, R.drawable.ic_users, "הצג את כל התורמים (" + valid.size() + ")", null, () -> showContributors(ctx, sheet, valid), Widgets.chevron(ctx));
            link.setPadding(Ui.dpi(ctx, 8), 0, Ui.dpi(ctx, 8), 0);
            all.addView(link);
        }
        return all;
    }

    /** One cell: the circle, the only target (it opens the profile), and the name under it as plain text. */
    private static View person(Context ctx, Person p) {
        LinearLayout cell = cell(ctx);
        cell.addView(circleTarget(ctx, avatar(ctx, p, CIRCLE_DP, Type.BODY), profileLabel(p), () -> Ui.openUrl(ctx, p.url())), centred());
        TextView name = Widgets.text(ctx, Type.SMALL, Colors.ON_SURFACE, Typeface.DEFAULT);
        name.setText(p.name);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(2);
        name.setPadding(0, Ui.dpi(ctx, 2), 0, 0);
        name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); // the circle's description already says it
        cell.addView(name);
        return cell;
    }

    /** The "+N" place of a full grid: a count that also opens the sheet with everyone, like the row below it. */
    private static View more(Context ctx, int n, Runnable all) {
        LinearLayout cell = cell(ctx);
        TextView count = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE, Widgets.bold());
        count.setText("+" + n);
        count.setGravity(Gravity.CENTER);
        count.setBackground(Ui.round(ctx, Colors.SURFACE_CONTAINER_HIGHEST, CIRCLE_DP / 2f));
        count.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cell.addView(circleTarget(ctx, count, "עוד " + n + " תורמים, הצגת הרשימה המלאה", all), centred());
        return cell;
    }

    /** One place of the grid: a column, centred, that shares the row evenly. */
    private static LinearLayout cell(Context ctx) {
        LinearLayout cell = Widgets.column(ctx);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(Ui.dpi(ctx, 4), Ui.dpi(ctx, 6), Ui.dpi(ctx, 4), Ui.dpi(ctx, 6));
        return cell;
    }

    /** The target keeps its own size, centred over the name (a column would stretch it to the cell's width, and with it the press highlight). */
    private static LinearLayout.LayoutParams centred() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        return lp;
    }

    /** The circle with a round press highlight a little wider than itself (a bigger touch area) and a button's role; the name stays outside it. */
    private static View circleTarget(Context ctx, View circle, String description, Runnable action) {
        FrameLayout t = new FrameLayout(ctx);
        int pad = Ui.dpi(ctx, TOUCH_SLOP_DP);
        t.setPadding(pad, pad, pad, pad);
        t.addView(circle, new FrameLayout.LayoutParams(Ui.dpi(ctx, CIRCLE_DP), Ui.dpi(ctx, CIRCLE_DP)));
        t.setBackground(Ui.ripple(ctx, 0x00000000, CIRCLE_DP / 2f + TOUCH_SLOP_DP));
        t.setClickable(true);
        t.setOnClickListener(x -> action.run());
        t.setContentDescription(description);
        t.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
        return t;
    }

    /** Everyone, one row each: picture, name and address; a row opens that profile. */
    static void showContributors(Context ctx, Sheet sheet, List<Person> people) {
        LinearLayout b = sheet.body();
        b.removeAllViews();
        TextView t = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        t.setText("תורמים לגרסת המקור");
        Ui.heading(t);
        t.setPadding(0, Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 8));
        b.addView(t);
        for (Person p : people) {
            LinearLayout row = Widgets.row(ctx);
            row.setMinimumHeight(Ui.dpi(ctx, 72));
            row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 8), Ui.dpi(ctx, 16), Ui.dpi(ctx, 8));
            row.setBackground(Ui.ripple(ctx, 0x00000000, 16));
            row.setClickable(true);
            row.setOnClickListener(v -> Ui.openUrl(ctx, p.url()));
            row.setContentDescription(profileLabel(p));
            row.addView(avatar(ctx, p, 48, Type.BODY), new LinearLayout.LayoutParams(Ui.dpi(ctx, 48), Ui.dpi(ctx, 48)));
            LinearLayout texts = Widgets.column(ctx);
            texts.setPadding(0, 0, Ui.dpi(ctx, 12), 0); // right = start (the screen is always right to left)
            TextView name = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE, Widgets.bold());
            name.setText(p.name);
            name.setTextDirection(View.TEXT_DIRECTION_RTL);
            texts.addView(name);
            TextView url = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
            url.setTextDirection(View.TEXT_DIRECTION_RTL);
            url.setText(ltr("github.com/" + p.login));
            texts.addView(url);
            row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            row.addView(Widgets.icon(ctx, R.drawable.ic_external, Colors.ON_SURFACE_DIM, 24));
            for (int i = 0; i < row.getChildCount(); i++) row.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            b.addView(Widgets.bleed(row, 16));
        }
        sheet.showCloseButton();
        sheet.show();
    }

    /**
     * Initials until the person's GitHub picture arrives (and for good when there is no network). The dark blue disc is the owner's alone;
     * the others' initials sit on the neutral disc of the "+N" place. Once a picture is set the letters go, so a picture with see-through
     * parts (a logo, a cut-out) shows nothing behind it; the owner's picture keeps the dark disc.
     */
    static FrameLayout avatar(Context ctx, Person p, int sizeDp, float letterSp) {
        boolean owner = OWNER.login.equals(p.login);
        FrameLayout f = new FrameLayout(ctx);
        TextView letter = Widgets.text(ctx, letterSp, owner ? 0xFFFFFFFF : Colors.ON_SURFACE, Widgets.bold());
        letter.setText(p.letters);
        letter.setGravity(Gravity.CENTER);
        letter.setBackground(Ui.round(ctx, owner ? INITIALS_BG : Colors.SURFACE_CONTAINER_HIGHEST, sizeDp / 2f));
        letter.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        f.addView(letter, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        ImageView photo = new ImageView(ctx) {
            @Override public void setImageBitmap(android.graphics.Bitmap b) {
                super.setImageBitmap(b);
                letter.setVisibility(b == null ? View.VISIBLE : View.INVISIBLE);
                setBackground(b != null && owner ? Ui.round(ctx, INITIALS_BG, sizeDp / 2f) : null);
            }
        };
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); }
        });
        photo.setClipToOutline(true);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        f.addView(photo, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        AvatarLoader.into(photo, p.login);
        return f;
    }

    /** The first letter of each of the first two words ("Amihay Hassan" gives "AH"). */
    static String initials(String name) {
        StringBuilder s = new StringBuilder();
        for (String w : name.trim().split("\\s+")) {
            if (w.isEmpty() || s.length() >= 2) continue;
            s.append(w.substring(0, w.offsetByCodePoints(0, 1)).toUpperCase());
        }
        return s.toString();
    }

    private static String profileLabel(Person p) { return "פרופיל GitHub של " + p.name + ", נפתח בדפדפן"; }

    private static LinearLayout link(Context ctx, int icon, String title, String summary, String url) {
        LinearLayout row = Widgets.linkRow(ctx, icon, title, summary, () -> Ui.openUrl(ctx, url), Widgets.icon(ctx, R.drawable.ic_external, Colors.ON_SURFACE_DIM, 24));
        row.setContentDescription((summary == null ? title : title + ". " + summary) + ", נפתח בדפדפן");
        return row;
    }
}
