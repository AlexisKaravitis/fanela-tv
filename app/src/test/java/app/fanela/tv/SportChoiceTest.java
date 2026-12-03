package app.fanela.tv;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.LinkedHashSet;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * SPEC-SPORT-CHOICE: football, basketball or both, per club. The migration of the old global switch, the teams a choice
 * shows (Club.teams), the choice a club gets (Teams.sports), the row names (Club.heading), the engine's signature, and
 * the sheet's first focus and key moves.
 */
public class SportChoiceTest {
    private SportTestKit.Ctx c;

    @Before public void setUp() throws Exception { c = SportTestKit.context(); I18n.use("en"); }
    @After public void tearDown() { I18n.use("en"); SportTestKit.delete(c.dir); }

    private SharedPreferences settings() { return c.getSharedPreferences("settings", 0); }
    private SharedPreferences engine() { return c.getSharedPreferences("engine", 0); }

    private void follow(String... ids) { settings().edit().putString("follow", String.join(",", ids)).commit(); }

    private static Teams.Club club(String id, String name, boolean basket) {
        Teams.Club k = new Teams.Club();
        k.id = id; k.name = name; k.gr = name; k.hasBasket = basket;
        return k;
    }

    // ---------- the migration (3.3) ----------
    @Test public void theSwitchOffMakesEveryBothSidesClubFootballOnly() {
        // Olympiacos, PAOK (both sides), Atromitos (football only)
        follow("435", "605", "6790");
        settings().edit().putBoolean("basket", false).commit();
        Teams.migrateSports(c);
        assertEquals("fc", settings().getString("sport_default", null));
        assertEquals("fc", settings().getString("sports_435", null));
        assertEquals("fc", settings().getString("sports_605", null));
        assertFalse("a club with one sport stores no choice", settings().contains("sports_6790"));
        assertFalse("the old switch is gone", settings().contains("basket"));
        assertEquals("1", settings().getString("sport_model", null));
        assertEquals("fc", Teams.sports(c, Teams.get(c, "435")));
        assertEquals("fc", Teams.sports(c, Teams.get(c, "6790")));
        assertArrayEquals(new String[]{"FC"}, Teams.get(c, "435").teams(Teams.sports(c, Teams.get(c, "435"))));
    }

    @Test public void theSwitchOnOrNeverSetKeepsBoth() {
        follow("435", "443");
        Teams.migrateSports(c);  // no "basket": it was on by default
        assertEquals("both", settings().getString("sport_default", null));
        assertEquals("both", settings().getString("sports_435", null));
        assertEquals("both", settings().getString("sports_443", null));
        assertArrayEquals(new String[]{"FC", "BC"}, Teams.get(c, "435").teams(Teams.sports(c, Teams.get(c, "435"))));
    }

    @Test public void theMigrationRunsOnceAndBeforeTheFirstRead() {
        follow("435");
        settings().edit().putBoolean("basket", false).commit();
        assertEquals("the first read migrates", "fc", Teams.sports(c, Teams.get(c, "435")));
        Teams.setSports(c, "435", "both");
        settings().edit().putBoolean("basket", false).commit();  // whatever is left of the old key
        Teams.migrateSports(c);
        assertEquals("a second run changes nothing", "both", Teams.sports(c, Teams.get(c, "435")));
    }

    @Test public void theEngineSignaturesAreRewrittenWithoutMakingClubsDue() {
        follow("435", "6790", "605");
        settings().edit().putBoolean("basket", false).commit();
        engine().edit().putString("sig_435", "false").putString("sig_6790", "false:US").putString("sig_605", "true").commit();
        Teams.migrateSports(c);
        assertEquals("fc", engine().getString("sig_435", null));
        assertEquals("fc:US", engine().getString("sig_6790", null));
        assertEquals("a stale signature stays stale (the club is due)", "true", engine().getString("sig_605", null));
        // the new signatures are what the engine computes, so nothing is due after an update
        assertEquals(engine().getString("sig_435", null), Engine.sig(Teams.sports(c, Teams.get(c, "435")), "GR"));
    }

    // ---------- the choice a club gets (3.2) ----------
    @Test public void aNewBothSidesClubTakesTheDefaultAndAStoredChoiceWins() {
        Teams.migrateSports(c);
        follow("435");
        Teams.Club oly = Teams.get(c, "435");
        assertEquals("both", Teams.sports(c, oly));
        Teams.setSportDefault(c, "fc");
        assertEquals("fc", Teams.sports(c, oly));
        Teams.setSports(c, "435", "bc");
        assertEquals("bc", Teams.sports(c, oly));
        Teams.setSports(c, "435", "junk");
        assertEquals("an unknown value is never stored", "bc", Teams.sports(c, oly));
        Teams.setSportDefault(c, "nonsense");
        assertEquals("fc", Teams.sportDefault(c));
    }

    @Test public void unfollowingDropsTheChoice() {
        Teams.migrateSports(c);
        follow("435", "605");
        Teams.setSports(c, "435", "bc");
        Teams.setFollowed(c, new LinkedHashSet<>(Arrays.asList("605")), null);
        assertFalse(settings().contains("sports_435"));
    }

    @Test public void oneSportClubsIgnoreTheChoice() {
        Teams.migrateSports(c);
        Teams.Club nba = club("nba13", "Lakers", true), el = club("elmad", "Real Madrid", true), atro = club("6790", "Atromitos", false);
        Teams.setSports(c, "nba13", "fc");
        Teams.setSports(c, "6790", "bc");
        assertEquals("bc", Teams.sports(c, nba));
        assertEquals("bc", Teams.sports(c, el));
        assertEquals("fc", Teams.sports(c, atro));
        assertFalse(nba.bothSides());
        assertFalse(atro.bothSides());
        assertTrue(club("435", "Olympiacos", true).bothSides());
    }

    // ---------- Club.teams per choice ----------
    @Test public void teamsFollowTheChoice() {
        Teams.Club oly = club("435", "Olympiacos", true);
        assertArrayEquals(new String[]{"FC", "BC"}, oly.teams("both"));
        assertArrayEquals(new String[]{"FC"}, oly.teams("fc"));
        assertArrayEquals(new String[]{"BC"}, oly.teams("bc"));
        assertTrue(oly.shows("BC", "bc"));
        assertFalse(oly.shows("FC", "bc"));
        assertFalse(oly.shows("BC", "fc"));
        assertEquals("BC", oly.mainTeam("bc"));
        assertEquals("FC", oly.mainTeam("both"));
        // a basketball side lost: football until it is back, whatever was stored
        Teams.Club lost = club("435", "Olympiacos", false);
        assertArrayEquals(new String[]{"FC"}, lost.teams("bc"));
        assertArrayEquals(new String[]{"BC"}, club("nba13", "Lakers", true).teams("fc"));
        assertArrayEquals(new String[]{"BC"}, club("elmad", "Real Madrid", true).teams("both"));
    }

    // ---------- the row names (7.2) ----------
    @Test public void rowNamesCarryTheSportForABasketballOnlyFollow() {
        Teams.Club oly = club("435", "Olympiacos", true);
        oly.gr = "Ολυμπιακός";
        assertEquals("Olympiacos", oly.heading("both"));
        assertEquals("Olympiacos", oly.heading("fc"));
        assertEquals("Olympiacos · Basketball", oly.heading("bc"));
        assertTrue(oly.sportInHeading("bc"));
        assertFalse(oly.sportInHeading("both"));
        I18n.use("el");
        assertEquals("Ολυμπιακός · Μπάσκετ", oly.heading("bc"));
        I18n.use("en");
        assertEquals("the NBA's names say it", "Lakers", club("nba13", "Lakers", true).heading("bc"));
        assertFalse(club("nba13", "Lakers", true).sportInHeading("bc"));
        assertEquals("Real Madrid · Basketball", club("elmad", "Real Madrid", true).heading("bc"));
        assertEquals("a lost side shows football, unmarked", "Olympiacos", club("435", "Olympiacos", false).heading("bc"));
    }

    @Test public void theSignatureIsTheChoiceAndOutsideGreeceTheCountry() {
        assertEquals("both", Engine.sig("both", "GR"));
        assertEquals("bc:US", Engine.sig("bc", "US"));
        assertFalse(Engine.sig("fc", "GR").equals(Engine.sig("both", "GR")));
    }

    // ---------- the sheet (4.3) ----------
    @Test public void theSheetFocusesTheDefaultTheBasketballGridOrTheCurrentChoice() {
        assertEquals("both", SportSheet.firstFocus(null, false, "both"));
        assertEquals("fc", SportSheet.firstFocus(null, false, "fc"));
        assertEquals("a EuroLeague grid", "bc", SportSheet.firstFocus(null, true, "both"));
        assertEquals("followed: its own choice", "fc", SportSheet.firstFocus("fc", true, "both"));
        assertEquals("both", SportSheet.firstFocus("both", false, "fc"));
        assertEquals(590, SportSheet.height(false), 0);
        assertEquals(706, SportSheet.height(true), 0);
        assertArrayEquals(new String[]{"both", "fc", "bc"}, SportSheet.CHOICES);
    }

    @Test public void theSheetsRowsMoveUpAndDownWithoutWrapping() {
        assertEquals(1, SportSheet.step(0, 4, SettingsLogic.DOWN));
        assertEquals(3, SportSheet.step(3, 4, SettingsLogic.DOWN));
        assertEquals(0, SportSheet.step(0, 3, SettingsLogic.UP));
        assertEquals(1, SportSheet.step(1, 3, SettingsLogic.LEFT));
        assertEquals(1, SportSheet.step(1, 3, SettingsLogic.RIGHT));
    }

    @Test public void theOptionsPageCyclesBothFootballBasketball() {
        assertEquals("fc", SettingsLogic.next(Arrays.asList(SportSheet.CHOICES), "both"));
        assertEquals("bc", SettingsLogic.next(Arrays.asList(SportSheet.CHOICES), "fc"));
        assertEquals("both", SettingsLogic.next(Arrays.asList(SportSheet.CHOICES), "bc"));
    }

    @Test public void theWordsOfEachChoice() {
        assertEquals("Football and basketball", SportSheet.words("both"));
        assertEquals("Football only", SportSheet.words("fc"));
        assertEquals("Basketball only", SportSheet.words("bc"));
        I18n.use("el");
        assertEquals("Μόνο μπάσκετ", SportSheet.words("bc"));
    }
}
