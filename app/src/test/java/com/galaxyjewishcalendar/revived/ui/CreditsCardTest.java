package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.update.UpdateCheck;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** The credit card of Settings: the original author, the others as equal circles three to a row, the licences and the source. */
@RunWith(RobolectricTestRunner.class)
public class CreditsCardTest {
    private final Application app = RuntimeEnvironment.getApplication();

    @Before public void noNetwork() { UpdateCheck.offline = true; }
    @After public void network() { UpdateCheck.offline = false; }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), out);
    }

    private List<View> all(ViewGroup card) { List<View> out = new ArrayList<>(); collect(card, out); return out; }

    private View byDescription(ViewGroup card, String start) {
        for (View v : all(card)) if (v.getContentDescription() != null && v.getContentDescription().toString().startsWith(start)) return v;
        return null;
    }

    private int count(ViewGroup card, Class<? extends View> type) {
        int n = 0;
        for (View v : all(card)) if (type.isInstance(v)) n++;
        return n;
    }

    private boolean has(ViewGroup card, String text) {
        for (View v : all(card)) if (v instanceof TextView && ((TextView) v).getText().toString().equals(text)) return true;
        return false;
    }

    private String opened(View tapped) {
        tapped.performClick();
        Intent i = shadowOf(app).getNextStartedActivity();
        return i == null ? null : i.getDataString();
    }

    private List<CreditsCard.Person> people(int n) {
        List<CreditsCard.Person> p = new ArrayList<>();
        for (int i = 0; i < n; i++) p.add(new CreditsCard.Person("Person" + i, "person-" + i));
        return p;
    }

    @Test public void theOriginalAuthorIsTitledAndOpensTheirProfile() {
        ViewGroup card = CreditsCard.build(app, Collections.emptyList(), new Sheet(app));
        assertTrue("the title", has(card, "פותח במקור על ידי"));
        View owner = byDescription(card, "פרופיל GitHub של עמיחי חסן");
        assertNotNull(owner);
        assertEquals("https://github.com/AmihayHassan", opened(owner));
    }

    @Test public void initialsAreTheFirstLettersOfTheFirstTwoWords() {
        assertEquals("AH", CreditsCard.OWNER.letters);
        assertEquals("AH", CreditsCard.initials("Amihay Hassan"));
        assertEquals("P", CreditsCard.initials("Person0"));
        assertEquals("AB", CreditsCard.initials("  ann  bob carl"));
        assertEquals("עח", CreditsCard.initials("עמיחי חסון"));
    }

    @Test public void aPictureWithSeeThroughPartsShowsNoLettersAndOnlyTheOwnerKeepsTheDarkDisc() {
        android.graphics.Bitmap clear = android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888); // fully transparent
        for (CreditsCard.Person p : new CreditsCard.Person[] {CreditsCard.OWNER, new CreditsCard.Person("Person0", "person-0")}) {
            android.widget.FrameLayout f = CreditsCard.avatar(app, p, 56, Type.BODY);
            View letters = f.getChildAt(0);
            android.widget.ImageView photo = (android.widget.ImageView) f.getChildAt(1);
            assertEquals("initials show before the picture arrives", View.VISIBLE, letters.getVisibility());
            photo.setImageBitmap(clear);
            assertEquals("no letters behind a loaded picture: " + p.login, View.INVISIBLE, letters.getVisibility());
            assertEquals("the dark disc is the owner's alone: " + p.login, p == CreditsCard.OWNER, photo.getBackground() != null);
        }
    }

    @Test public void noOthersMeansNoSectionForThem() {
        assertFalse(has(CreditsCard.build(app, Collections.emptyList(), new Sheet(app)), "תורמים לגרסת המקור"));
        assertTrue(has(CreditsCard.build(app, people(1), new Sheet(app)), "תורמים לגרסת המקור"));
    }

    @Test public void fiveOthersAreEqualCirclesThreeThenTwoAndEachOpensItsOwnProfile() {
        ViewGroup card = CreditsCard.build(app, people(5), new Sheet(app));
        card.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        List<View> circles = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            View c = byDescription(card, "פרופיל GitHub של Person" + i);
            assertNotNull("circle " + i, c);
            circles.add(c);
            assertEquals("https://github.com/person-" + i, opened(c));
        }
        ViewGroup row1 = (ViewGroup) circles.get(0).getParent().getParent(), row2 = (ViewGroup) circles.get(3).getParent().getParent(); // circle, its cell, the row
        assertEquals(3, row1.getChildCount());
        assertEquals(2, row2.getChildCount());
        assertEquals("the third is in the first row", row1, circles.get(2).getParent().getParent());
        for (ViewGroup row : new ViewGroup[] {row1, row2}) // a row with fewer than three shares its width evenly: one is centred, two sit at a quarter and three quarters
            for (int i = 0; i < row.getChildCount(); i++) {
                android.widget.LinearLayout.LayoutParams lp = (android.widget.LinearLayout.LayoutParams) row.getChildAt(i).getLayoutParams();
                assertEquals(1f, lp.weight, 0f);
                assertEquals(0, lp.width);
            }
        for (View c : circles) {
            ViewGroup cell = (ViewGroup) c.getParent();
            assertTrue("the name is under the circle", has(cell, "Person" + circles.indexOf(c)));
            assertFalse("only the circle is a target: the cell is not", cell.isClickable());
            assertTrue("the target is just the circle (and its slop), centred, not as wide as the cell", c.getMeasuredWidth() < cell.getMeasuredWidth() && c.getMeasuredWidth() <= (int) (70 * app.getResources().getDisplayMetrics().density));
            for (View v : all(cell)) if (v instanceof TextView) assertFalse("the name is plain text", v.isClickable());
        }
    }

    @Test public void sevenOthersShowFiveAndACountAndARowToSeeEveryone() {
        Sheet sheet = new Sheet(app);
        ViewGroup card = CreditsCard.build(app, people(7), sheet);
        for (int i = 0; i < 5; i++) assertNotNull("person " + i, byDescription(card, "פרופיל GitHub של Person" + i));
        assertEquals("the sixth place is the count, not a person", null, byDescription(card, "פרופיל GitHub של Person5"));
        assertTrue("+2", has(card, "+2"));
        View row = null;
        for (View v : all(card)) if (v instanceof TextView && ((TextView) v).getText().toString().equals("הצג את כל התורמים (7)")) row = (View) v.getParent().getParent();
        assertNotNull("the row that opens the list", row);
        row.performClick();
        assertTrue(sheet.isShowing());
        for (int i = 0; i < 7; i++) assertEquals("https://github.com/person-" + i, opened(byDescription(sheet.body(), "פרופיל GitHub של Person" + i)));
    }

    @Test public void theCountCircleOpensTheSameListAsTheRowBelow() {
        Sheet sheet = new Sheet(app);
        ViewGroup card = CreditsCard.build(app, people(9), sheet);
        View count = byDescription(card, "עוד 4 תורמים");
        assertNotNull("the +4 circle", count);
        count.performClick();
        assertTrue(sheet.isShowing());
        assertNotNull("everyone is in the list", byDescription(sheet.body(), "פרופיל GitHub של Person8"));
    }

    @Test public void anEditionShowsItsLogosOnAPlateOnlyWhenItHasAny() {
        int icon = com.galaxyjewishcalendar.revived.R.drawable.ic_external;
        assertEquals(0, count(CreditsCard.editionCard(app, CreditsCard.Edition.standard("X", "t", new int[0], Collections.emptyList())), android.widget.ImageView.class));
        assertEquals(2, count(CreditsCard.editionCard(app, CreditsCard.Edition.standard("X", "t", new int[] {icon, icon}, Collections.emptyList())), android.widget.ImageView.class));
    }

    private float heightDp(ViewGroup card) {
        float dp = app.getResources().getDisplayMetrics().density;
        card.measure(View.MeasureSpec.makeMeasureSpec((int) (360 * dp), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return card.getMeasuredHeight() / dp;
    }

    /** A body taller than COLLAPSE_DP keeps whole rows up to it and folds the rest behind "הצג עוד", which opens them. */
    @Test public void aVeryTallEditionBodyFoldsWholeRowsBehindShowMore() {
        float dp = app.getResources().getDisplayMetrics().density;
        CreditsCard.Edition own = new CreditsCard.Edition(ctx -> {
            android.widget.LinearLayout l = new android.widget.LinearLayout(ctx);
            l.setOrientation(android.widget.LinearLayout.VERTICAL);
            for (int i = 0; i < 30; i++) l.addView(new View(ctx), new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (100 * dp)));
            return l;
        });
        ViewGroup card = CreditsCard.editionCard(app, own);
        assertTrue("fixed heading", has(card, "מופץ על ידי"));
        assertTrue("fixed tag", has(card, "גרסה מותאמת"));
        assertTrue("height " + heightDp(card), heightDp(card) <= CreditsCard.COLLAPSE_DP + 120);
        View more = null;
        for (View v : all(card)) if (v instanceof TextView && ((TextView) v).getText().toString().equals("הצג עוד")) more = v;
        assertNotNull(more);
        more.performClick();
        assertTrue("everything shown: " + heightDp(card), heightDp(card) >= 3000);
        assertFalse(has(card, "הצג עוד"));
    }

    @Test public void aShortEditionBodyHasNoShowMore() {
        ViewGroup card = CreditsCard.editionCard(app, CreditsCard.Edition.standard("חברה", "טקסט", new int[0], Collections.emptyList()));
        assertFalse(has(card, "הצג עוד"));
    }

    @Test public void aModifiedEditionHasItsOwnCardAndIsNeverAmongTheContributors() {
        CreditsCard.Edition e = CreditsCard.Edition.standard("חברת דוגמה", "מהדורה עם שינויים.", new int[0], Arrays.asList(new CreditsCard.Edition.Link(com.galaxyjewishcalendar.revived.R.drawable.ic_external, "אתר", "https://example.com")));
        ViewGroup card = CreditsCard.editionCard(app, e);
        assertTrue("fixed heading", has(card, "מופץ על ידי"));
        assertTrue("fixed tag", has(card, "גרסה מותאמת"));
        assertFalse("never the contributors title", has(card, "תורמים לגרסת המקור"));
        assertTrue("the edition's own text", has(card, "מהדורה עם שינויים."));
        assertEquals("https://example.com", opened(byDescription(card, "אתר")));
        assertEquals("the original has no edition", null, CreditsCard.EDITION);
    }

    @Test public void sixOthersAreAllInline() {
        ViewGroup card = CreditsCard.build(app, people(6), new Sheet(app));
        for (int i = 0; i < 6; i++) assertNotNull("person " + i, byDescription(card, "פרופיל GitHub של Person" + i));
        assertFalse(has(card, "הצג את כל התורמים (6)"));
    }

    @Test public void aLargeFontMeansTwoToARowAndTheCountTakesTheFourthPlace() {
        android.content.res.Configuration c = new android.content.res.Configuration(app.getResources().getConfiguration());
        c.fontScale = 1.5f;
        android.content.Context big = app.createConfigurationContext(c);
        ViewGroup card = CreditsCard.build(big, people(5), new Sheet(big));
        View first = byDescription(card, "פרופיל GitHub של Person0");
        assertEquals("two to a row", 2, ((ViewGroup) first.getParent()).getChildCount());
        assertNotNull(byDescription(card, "פרופיל GitHub של Person2"));
        assertEquals(null, byDescription(card, "פרופיל GitHub של Person3"));
        assertTrue(has(card, "+2"));
    }

    @Test public void aLoginThatIsNotPlainIsLeftOut() {
        ViewGroup card = CreditsCard.build(app, Arrays.asList(new CreditsCard.Person("Bad", "x/../y"), new CreditsCard.Person("Good", "good")), new Sheet(app));
        assertEquals("only the good one is shown", null, byDescription(card, "פרופיל GitHub של Bad"));
        assertNotNull(byDescription(card, "פרופיל GitHub של Good"));
    }

    @Test public void theLibrariesRowOpensTheListAndTheSourceRowOpensTheProject() {
        Sheet sheet = new Sheet(app);
        ViewGroup card = CreditsCard.build(app, Collections.emptyList(), sheet);
        for (View v : all(card)) if (v instanceof TextView && ((TextView) v).getText().toString().equals("ספריות ורישיונות")) ((View) v.getParent().getParent()).performClick();
        assertTrue("the row opens the list, not the browser", sheet.isShowing() && shadowOf(app).getNextStartedActivity() == null);
        assertEquals(UpdateCheck.repoUrl(), opened(byDescription(card, "קוד המקור זמין באתר GitHub")));
    }

    private boolean shows(ViewGroup v, String part) {
        for (View x : all(v)) if (x instanceof TextView && ((TextView) x).getText().toString().contains(part)) return true;
        return false;
    }

    private static void settle() { shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1)); }

    @Test public void aLibraryRowShowsItsLicenceWithTheSourceLinkAndBackReturnsToTheList() {
        String[][] expected = {
            {"רישיון האפליקציה, רישיון GPL-3.0", "GNU GENERAL PUBLIC LICENSE", UpdateCheck.repoUrl()},
            {"KosherJava, רישיון LGPL-2.1", "GNU LESSER GENERAL PUBLIC LICENSE", "https://github.com/KosherJava/zmanim"},
            {"hebcal, רישיון BSD-2-Clause", "BSD 2-Clause License", "https://github.com/hebcal/hebcal-learning"},
            {"Lucide, רישיון ISC", "ISC License", "https://github.com/lucide-icons/lucide"},
            {"Feather, רישיון MIT", "The MIT License", "https://github.com/feathericons/feather"},
        };
        Sheet sheet = new Sheet(app);
        CreditsCard.showLibraries(app, sheet);
        for (String[] e : expected) {
            byDescription(sheet, e[0]).performClick();
            settle();
            assertTrue(e[0], shows(sheet, e[1]));
            if (e[2].equals(UpdateCheck.repoUrl())) assertTrue("NOTICE comes with the app's licence, its list on separate lines", shows(sheet, "ADDITIONAL TERMS") && shows(sheet, "\nc. in that same credit card") && shows(sheet, "\n\nYou may show"));
            assertEquals(e[2], opened(byDescription(sheet, "קוד המקור ב־GitHub")));
            sheet.onBack();
            settle();
            assertNotNull("back to the list after " + e[0], byDescription(sheet, e[0]));
            assertTrue(sheet.isShowing());
        }
        sheet.onBack(); // on the list itself Back closes the card
        settle();
        assertFalse(sheet.isShowing());
    }
}
