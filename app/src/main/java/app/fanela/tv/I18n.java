package app.fanela.tv;

import android.content.Context;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Greek / English text for cards, rows, banners and settings. Team names: Greek map or the source's English name.
 * The language is per thread (load() at the start of every background pass), so a change made in Settings while a
 * draw is running can never mix two languages on one row; the next pass picks it up.
 */
final class I18n {
    private static volatile String global = "en";
    private static final ThreadLocal<String> LANG = new ThreadLocal<String>() {
        @Override protected String initialValue() { return global; }
    };
    private static final Map<String, String[]> T = new HashMap<>();

    static void load(Context c) {
        String l = c.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("lang", "en");
        global = l;
        LANG.set(l);
        try { h24 = android.text.format.DateFormat.is24HourFormat(c); } catch (Throwable ignored) { }
    }

    /** This thread only (design checks): draw in another language without touching the setting. */
    static void use(String l) { LANG.set("el".equals(l) ? "el" : "en"); }

    static String lang() { return LANG.get(); }
    static boolean el() { return "el".equals(LANG.get()); }

    static String t(String key) {
        String[] v = T.get(key);
        if (v == null) return key;
        return el() ? v[0] : v[1];
    }

    static boolean has(String key) { return T.containsKey(key); }

    static String f(String key, Object... a) { return String.format(Locale.ROOT, t(key), a); }

    static Locale locale() { return el() ? new Locale("el", "GR") : Locale.UK; }

    // Also published as docs/PRIVACY.md (linked from the release page). Keep both in step.
    private static final String PRIVACY_EN =
        "Fanela has no accounts, no ads and no analytics, and it doesn't collect personal information.\n\n"
        + "What stays on your TV: the clubs you follow, your language and other settings, and saved fixtures and images. "
        + "Clearing the app's data or uninstalling Fanela deletes them.\n\n"
        + "What goes over the internet: to show fixtures, scores and channels, Fanela downloads public sports data from the services "
        + "listed under \"Sources and credits\". Like any web request, these services can see your TV's IP address. "
        + "Fanela doesn't send them anything about you, and it doesn't use your location.\n\n"
        + "Home-screen rows (Android TV only): if you turn them on, Fanela gives the TV's home screen pictures of match cards to display. "
        + "They stay on the TV.\n\n"
        + "Second-half alert: if you turn it on, Fanela checks the score of your club's match during half-time, from the same "
        + "sports sources and only while the TV is on, and draws a small card over the screen when the second half is about to "
        + "start and when it has started. Its permission only lets it draw that card: it can't see what is on the screen.\n\n"
        + "Children: Fanela is a general-audience app and doesn't knowingly collect information from anyone.\n\n"
        + "Changes: if this policy changes, the new version will be in the app and on its release page.";
    private static final String PRIVACY_EL =
        "Το Fanela δεν έχει λογαριασμούς, διαφημίσεις ή στατιστικά χρήσης και δεν συλλέγει προσωπικά στοιχεία.\n\n"
        + "Τι μένει στην τηλεόρασή σου: οι ομάδες που ακολουθείς, η γλώσσα και οι υπόλοιπες ρυθμίσεις, καθώς και το αποθηκευμένο πρόγραμμα "
        + "και οι εικόνες. Διαγράφονται αν καθαρίσεις τα δεδομένα της εφαρμογής ή την απεγκαταστήσεις.\n\n"
        + "Τι περνά από το διαδίκτυο: για να δείξει πρόγραμμα, σκορ και κανάλια, το Fanela κατεβάζει δημόσια αθλητικά στοιχεία από τις υπηρεσίες "
        + "της ενότητας «Πηγές και ευχαριστίες». Όπως σε κάθε σύνδεση, οι υπηρεσίες αυτές βλέπουν τη διεύθυνση IP της τηλεόρασης. "
        + "Το Fanela δεν τους στέλνει τίποτα για σένα και δεν χρησιμοποιεί την τοποθεσία σου.\n\n"
        + "Σειρές στην αρχική οθόνη (μόνο Android TV): αν τις ενεργοποιήσεις, το Fanela δίνει στην αρχική οθόνη εικόνες με τους αγώνες. "
        + "Μένουν στην τηλεόραση.\n\n"
        + "Ειδοποίηση β' ημιχρόνου: αν την ενεργοποιήσεις, το Fanela ελέγχει το σκορ του αγώνα της ομάδας σου στο ημίχρονο, από τις "
        + "ίδιες αθλητικές πηγές και μόνο όταν η τηλεόραση είναι ανοιχτή, και δείχνει μια μικρή κάρτα πάνω στην οθόνη λίγο πριν "
        + "και μόλις ξεκινήσει το β' ημίχρονο. Η άδειά του του επιτρέπει μόνο να δείξει την κάρτα: δεν βλέπει τι παίζει στην οθόνη.\n\n"
        + "Παιδιά: το Fanela απευθύνεται σε όλους και δεν συλλέγει εν γνώσει του στοιχεία από κανέναν.\n\n"
        + "Αλλαγές: αν αλλάξει η πολιτική, η νέα έκδοση θα υπάρχει στην εφαρμογή και στη σελίδα των εκδόσεών της.";

    private static void p(String k, String gr, String en) { T.put(k, new String[]{gr, en}); }
    static {
        // days and pills
        p("today", "Σήμερα", "Today"); p("tomorrow", "Αύριο", "Tomorrow"); p("yesterday", "Χθες", "Yesterday");
        p("final", "Τελικό", "Final"); p("win", "Νίκη", "Win"); p("draw", "Ισοπαλία", "Draw"); p("loss", "Ήττα", "Loss");
        p("pens", "πέν.", "pens"); p("penalties", "Πέναλτι", "Penalties"); p("chip_aet", "Παράταση", "AET"); p("chip_pens", "Πέναλτι", "Pens"); p("chip_tba", "Θα οριστεί", "Time TBA"); p("time_tba", "Ώρα: θα οριστεί", "Time TBA");
        p("channel_tba", "Κανάλι: θα ανακοινωθεί", "Channel: to be announced"); p("likely", "Πιθανό", "Likely");
        p("not_updated", "⚠ Χωρίς ενημέρωση", "⚠ Not updated"); p("last_update", "τελευταία ενημέρωση", "last updated");
        p("on", "στο", "on"); p("likely_channel", "πιθανό", "likely"); p("likely_channel_cap", "Πιθανό", "Likely"); p("live", "LIVE", "LIVE");
        // detail codes
        p("HT", "Ημίχρονο", "Half-time"); p("FT", "Τελικό", "Full time"); p("FT_PEN", "Τελικό (πέναλτι)", "Full time (pens)");
        p("FT_AET", "Τελικό (παράταση)", "Full time (AET)"); p("POSTPONED", "Αναβολή", "Postponed");
        p("CANCELLED", "Ακύρωση", "Cancelled"); p("ABANDONED", "Οριστική διακοπή", "Abandoned");
        p("SUSPENDED", "Διακοπή", "Suspended"); p("DELAYED", "Καθυστέρηση", "Delayed");
        p("IN_PROGRESS", "Σε εξέλιξη", "In progress"); p("AWAITING", "Αναμονή αποτελέσματος", "Awaiting result");
        p("BREAK", "Διάλειμμα", "Break"); p("ET_HT", "Ημίχρονο παράτασης", "Extra-time break");
        p("SHOOTOUT", "Πέναλτι", "Penalty shoot-out"); p("END_90", "Τέλος κανονικής διάρκειας", "End of normal time");
        p("END_120", "Τέλος παράτασης", "End of extra time");
        // competitions
        p("gre.1", "Super League", "Super League"); p("gre.cup", "Κύπελλο Ελλάδας", "Greek Cup");
        p("gre.super_cup", "Super Cup Ελλάδας", "Greek Super Cup"); p("uefa.champions", "Champions League", "Champions League");
        p("uefa.champions_qual", "Champions League · προκρ.", "Champions League · qual."); p("uefa.europa", "Europa League", "Europa League");
        p("uefa.europa_qual", "Europa League · προκρ.", "Europa League · qual."); p("uefa.europa.conf", "Conference League", "Conference League");
        p("uefa.europa.conf_qual", "Conference League · προκρ.", "Conference League · qual."); p("uefa.super_cup", "UEFA Super Cup", "UEFA Super Cup");
        p("club.friendly", "Φιλικό", "Friendly"); p("euroleague", "EuroLeague", "EuroLeague"); p("euroleague.po", "EuroLeague · Playoffs", "EuroLeague · Playoffs");
        p("euroleague.ff", "EuroLeague · Final Four", "EuroLeague · Final Four"); p("euroleague.pi", "EuroLeague · Play-In", "EuroLeague · Play-In");
        p("eurocup", "EuroCup", "EuroCup"); p("gbl", "Basket League", "Basket League"); p("esp.acb", "Liga Endesa", "Liga Endesa"); p("ita.lba", "Lega Basket", "Lega Basket"); p("tur.bsl", "Basketbol Süper Ligi", "Basketbol Süper Ligi"); p("ger.bbl", "BBL", "BBL"); p("fra.proa", "Betclic Élite", "Betclic Élite"); p("aba", "ABA Liga", "ABA Liga"); p("gbl.cup", "Κύπελλο μπάσκετ", "Basketball Cup"); p("gbl.super_cup", "Super Cup μπάσκετ", "Basketball Super Cup");
        p("bcl", "Basketball Champions League", "Basketball Champions League"); p("fiba.europe_cup", "FIBA Europe Cup", "FIBA Europe Cup");
        // leagues outside Greece (ESPN slugs) and their usual cups
        p("eng.1", "Premier League", "Premier League"); p("esp.1", "LaLiga", "LaLiga"); p("ita.1", "Serie A", "Serie A");
        p("ger.1", "Bundesliga", "Bundesliga"); p("fra.1", "Ligue 1", "Ligue 1"); p("por.1", "Liga Portugal", "Liga Portugal");
        p("ned.1", "Eredivisie", "Eredivisie"); p("tur.1", "Süper Lig", "Süper Lig"); p("usa.1", "MLS", "MLS");
        p("bra.1", "Brasileirão", "Brasileirão"); p("arg.1", "Liga Profesional", "Argentine Primera"); p("ksa.1", "Saudi Pro League", "Saudi Pro League");
        p("nba", "NBA", "NBA");
        p("eng.fa", "FA Cup", "FA Cup"); p("eng.league_cup", "League Cup", "League Cup"); p("esp.copa_del_rey", "Copa del Rey", "Copa del Rey");
        p("ita.coppa_italia", "Coppa Italia", "Coppa Italia"); p("ger.dfb_pokal", "DFB-Pokal", "DFB-Pokal");
        p("fra.coupe_de_france", "Coupe de France", "Coupe de France"); p("por.taca.portugal", "Taça de Portugal", "Taça de Portugal");
        p("ned.cup", "KNVB Beker", "KNVB Cup"); p("usa.open", "US Open Cup", "US Open Cup");
        p("concacaf.champions", "Concacaf Champions Cup", "Concacaf Champions Cup");
        p("conmebol.libertadores", "Copa Libertadores", "Copa Libertadores"); p("conmebol.sudamericana", "Copa Sudamericana", "Copa Sudamericana");
        p("afc.champions", "AFC Champions League", "AFC Champions League");
        // home screen
        p("app", "Fanela", "Fanela"); p("settings", "Ρυθμίσεις", "Settings");
        p("updated", "Ενημερώθηκε %s", "Updated %s"); p("updating", "Ενημερώνεται…", "Updating…");
        p("offline", "Χωρίς σύνδεση · αποθηκευμένο πρόγραμμα", "Offline · showing saved fixtures");
        p("empty_title", "Ακολούθησε τις ομάδες σου", "Follow your clubs");
        p("empty_text", "Διάλεξε τις ομάδες που υποστηρίζεις και θα βλέπεις εδώ τον επόμενο αγώνα, το σκορ και σε ποιο κανάλι παίζει.",
            "Pick the clubs you support. You'll see their next match, the score and which channel it's on, right here.");
        p("choose_clubs", "Επιλογή ομάδων", "Choose clubs");
        p("loading_club", "Φόρτωση αγώνων…", "Getting fixtures…"); p("load_failed", "Δεν φόρτωσαν οι αγώνες. Έλεγξε τη σύνδεση της τηλεόρασης στο διαδίκτυο. Θα γίνει νέα προσπάθεια σε λίγο.",
            "Couldn't load fixtures. Check the TV's internet connection. Fanela will try again shortly.");
        // where a line is all there is room for (a Matchday row's slim line)
        p("load_failed_short", "Δεν φόρτωσαν οι αγώνες. Νέα προσπάθεια σε λίγο.", "Couldn't load fixtures. Trying again shortly.");
        p("no_connection", "Χωρίς σύνδεση", "No connection");
        p("no_fixtures", "Δεν υπάρχουν αγώνες στο πρόγραμμα αυτή τη στιγμή.", "No fixtures scheduled right now.");
        p("open_app", "Άνοιγμα %s", "Open %s"); p("get_app", "Λήψη %s", "Get %s"); p("app_missing", "Το %s δεν είναι εγκατεστημένο σε αυτή την τηλεόραση.", "%s isn't installed on this TV.");
        p("close", "Κλείσιμο", "Close");
        p("channel_note", "Αναμενόμενο κανάλι, με βάση τα τηλεοπτικά δικαιώματα της γηπεδούχου. Επιβεβαίωσέ το στον οδηγό του παρόχου σου.",
            "Expected channel, based on the home team's TV rights. Check your provider's guide to be sure.");
        p("usually", "Πιθανό", "Likely");  // one hedge word everywhere, the season table included
        p("check_guide", "Δες τον οδηγό του παρόχου σου", "Check your provider's guide");
        // the same advice where a cell is too narrow for it (the Club fixture row's 330 px watch cell)
        p("check_guide_short", "Δες τον οδηγό σου", "Check your provider's guide");
        p("selected", "επιλεγμένο", "selected");
        p("checked_title", "Τελευταίος έλεγχος με τις επίσημες σελίδες των διοργανώσεων:", "Last checked against the competitions' official pages:");
        p("no_official_list", "δεν δημοσιεύει λίστα για άλλες χώρες", "publishes no list for other countries");
        p("no_table_note", "Το Fanela δεν έχει ακόμη τους τηλεοπτικούς συνεργάτες αυτής της διοργάνωσης για τη χώρα σου.",
            "Fanela doesn't have this competition's TV partners for your country yet.");
        p("usually_on", "πιθανό στο %s", "likely on %s"); p("usually_on_cap", "Πιθανό στο %s", "Likely on %s");
        p("on_channels", "στο %s", "on %s"); p("on_channels_cap", "Στο %s", "On %s"); p("or", "ή", "or"); p("channel_no", "κανάλι %s", "ch. %s");
        p("table_note", "Από τη λίστα τηλεοπτικών συνεργατών της διοργάνωσης για αυτή τη σεζόν. Το ακριβές κανάλι θα το βρεις στον οδηγό του παρόχου σου.",
            "From the competition's list of TV partners for this season. Your provider's guide will have the exact channel.");
        // settings
        p("welcome_title", "Καλώς ήρθες στο Fanela", "Welcome to Fanela");
        p("welcome_text", "Διάλεξε γλώσσα, χώρα και τις ομάδες που ακολουθείς. Μπορείς να τα αλλάξεις όποτε θέλεις από τις Ρυθμίσεις.",
            "Choose your language, your country and the clubs you follow. You can change them any time in Settings.");
        p("language_country_title", "Γλώσσα και χώρα", "Language and country");
        p("football_group", "Ποδόσφαιρο", "Football"); p("basketball_group", "Μπάσκετ", "Basketball");
        p("no_country", "Καμία", "None");
        p("tv_country", "Η χώρα της τηλεόρασης", "This TV's country");
        p("fixtures_only", "Μόνο πρόγραμμα και σκορ, χωρίς κανάλια", "Fixtures and scores only, no TV info");
        p("tv_country_fixtures_only", "Η χώρα της τηλεόρασης · μόνο πρόγραμμα και σκορ", "This TV's country · fixtures and scores only");
        p("language_title", "Γλώσσα", "Language"); p("done", "Έτοιμο", "Done"); p("skip", "Παράλειψη", "Skip for now");
        p("favourite", "Αγαπημένη ομάδα", "Favourite club");
        p("favourite_hint", "Το Fanela παίρνει τα χρώματά της", "Fanela takes on its colours");
        p("country", "Χώρα", "Country");
        p("country_hint", "Για τα κανάλια που βλέπεις και ποιες λίγκες εμφανίζονται πρώτες", "Sets the TV channels you see, and which leagues come first");
        p("loading_clubs", "Φόρτωση ομάδων…", "Getting the clubs…");
        p("clubs_failed", "Δεν φόρτωσαν οι ομάδες. Έλεγξε τη σύνδεση και πάτα ξανά OK στη λίγκα.",
            "Couldn't get the clubs. Check the connection, then press OK on the league again.");
        p("saved_hint", "Οι αλλαγές αποθηκεύονται αμέσως.", "Changes are saved straight away.");
        p("clubs", "Οι ομάδες σου", "Your clubs");
        p("clubs_hint", "Πάτα OK σε μια ομάδα για να την ακολουθήσεις ή να την αφήσεις.", "Press OK on a club to follow or unfollow it.");
        p("options", "Επιλογές", "Options"); p("language", "Γλώσσα · Language", "Language · Γλώσσα"); p("language_plain", "Γλώσσα · Language", "Language"); p("lang_value", "Ελληνικά", "English");
        // football, basketball or both, per club (SPEC-SPORT-CHOICE 4.4, 6, 8)
        p("sport_q", "Ποιους αγώνες θέλεις να βλέπεις;", "Which games do you want to see?");
        p("sport_both", "Ποδόσφαιρο και μπάσκετ", "Football and basketball");
        p("sport_fc", "Μόνο ποδόσφαιρο", "Football only"); p("sport_bc", "Μόνο μπάσκετ", "Basketball only");
        p("sport_stop", "Να μην την ακολουθώ πια", "Stop following");
        p("sport_hint", "Το αλλάζεις όποτε θες: πάτα OK στην ομάδα.", "Change it any time: press OK on the club.");
        p("sports_row", "Ποδόσφαιρο και μπάσκετ", "Football and basketball");
        // the second-half alert (SPEC-HALFTIME)
        p("ht_row", "Ειδοποίηση β' ημιχρόνου", "Second-half alert");
        p("ht_row_hint", "Μια μικρή κάρτα πάνω από ό,τι βλέπεις, λίγο πριν και μόλις ξεκινά το β' ημίχρονο της ομάδας σου",
            "A small card over whatever you're watching, just before and as your club's second half starts");
        p("ht_row_hint_ask", "Χρειάζεται την άδεια «Εμφάνιση πάνω από άλλες εφαρμογές»: πάτα OK, ενεργοποίησε το Fanela και μετά πάτα Πίσω",
            "Needs the \"Display over other apps\" permission: press OK, turn Fanela on, then press Back");
        p("ht_row_hint_plain", "Ως απλό μήνυμα: αυτή η τηλεόραση δεν επιτρέπει κάρτες πάνω από άλλες εφαρμογές",
            "As a plain message: this TV doesn't let apps show cards over others");
        p("ht_needs", "Χρειάζεται άδεια", "Needs permission");
        p("ht_eyebrow", "Β' ΗΜΙΧΡΟΝΟ", "SECOND HALF");
        p("ht_eyebrow_bc", "3Η ΠΕΡΙΟΔΟΣ", "THIRD QUARTER");
        p("ht_label", "Β' ημίχρονο", "Second half");
        p("ht_label_bc", "3η περίοδος", "Third quarter");
        p("ht_soon", "Ξεκινά σε λίγο", "Starting soon");
        p("ht_started", "Ξεκίνησε", "Under way");
        p("ht_started_bc", "Ξεκίνησε", "Under way");
        p("ht_sample", "Έτσι θα το βλέπεις", "This is how it will look");
        p("ht_channel", "Παρακολούθηση αγώνα", "Match watch");
        p("ht_watching", "Το Fanela περιμένει το β' ημίχρονο", "Fanela is waiting for the second half");
        p("ht_new", "Νέο: ειδοποίηση β' ημιχρόνου", "New: second-half alert");
        p("ht_new_where", "Ρυθμίσεις › Επιλογές", "Settings › Options");
        p("sports_row_hint", "Για κάθε ομάδα που έχει και τα δύο, διάλεξε ποιους αγώνες βλέπεις",
            "For each club that plays both, choose which games you see");
        p("sports_count_one", "%d ομάδα", "%d club"); p("sports_count", "%d ομάδες", "%d clubs");
        p("sports_intro", "Οι ομάδες που ακολουθείς και έχουν και τα δύο. Πάτα OK σε μια ομάδα για να αλλάξεις τι βλέπεις.",
            "Clubs you follow that play both. Press OK on a club to change what you see.");
        p("sport_v_both", "Και τα δύο", "Both"); p("sport_v_fc", "Ποδόσφαιρο", "Football"); p("sport_v_bc", "Μπάσκετ", "Basketball");
        p("plays_both", "Έχει ποδόσφαιρο και μπάσκετ", "Plays football and basketball");
        p("following_club", "Ακολουθείς: %s", "Following %s");
        p("rows", "Σειρές στην αρχική οθόνη", "Home-screen rows");
        p("rows_hint", "Μια σειρά για κάθε ομάδα στην αρχική οθόνη της τηλεόρασης", "A row for each club on the TV's home screen");
        p("rows_hint_sports", "Μια σειρά για κάθε ομάδα και άθλημα στην αρχική οθόνη της τηλεόρασης",
            "A row for each club and sport on the TV's home screen");
        p("rows_unsupported", "Η αρχική οθόνη αυτής της τηλεόρασης δεν δείχνει σειρές από εφαρμογές (π.χ. Google TV). Άνοιξε το Fanela για το πρόγραμμα.",
            "This TV's home screen doesn't show rows from apps (Google TV, for example). Open Fanela to see your fixtures.");
        p("about", "Σχετικά", "About");
        p("independent_title", "Ανεξάρτητη εφαρμογή", "Independent app");
        p("independent", "Το Fanela δεν συνδέεται με καμία ομάδα, διοργάνωση ή κανάλι και δεν έχει την έγκρισή τους. Τα ονόματα και τα σήματα των ομάδων ανήκουν στις ομάδες και εμφανίζονται μόνο για να φαίνεται ποια ομάδα παίζει.",
            "Fanela isn't affiliated with or endorsed by any club, league or broadcaster. Club names and crests belong to the clubs and are shown only to identify who is playing.");
        p("sources_title", "Από πού έρχονται τα στοιχεία", "Where the information comes from");
        p("sources_full", "Πρόγραμμα και σκορ: ESPN, EuroLeague, TheSportsDB. Κανάλια και σήματα: οδηγοί προγράμματος MagentaTV και Sport24, SofaScore. Εκτός Ελλάδας: οι λίστες τηλεοπτικών συνεργατών που δημοσιεύουν οι διοργανώσεις και η UEFA. Οι ώρες και τα κανάλια μπορεί να αλλάξουν. Γραμματοσειρά: Google Sans (SIL Open Font License).",
            "Fixtures and scores: ESPN, EuroLeague, TheSportsDB. Channels and crests: the MagentaTV and Sport24 TV guides, SofaScore. Outside Greece: the TV partner lists the leagues and UEFA publish. Times and channels can change. Font: Google Sans (SIL Open Font License).");
        p("sources_store", "Πρόγραμμα και σκορ: ESPN, EuroLeague, TheSportsDB. Κανάλια: τα τηλεοπτικά δικαιώματα κάθε ομάδας για τη σεζόν και, εκτός Ελλάδας, οι λίστες τηλεοπτικών συνεργατών των διοργανώσεων. Οι ώρες και τα κανάλια μπορεί να αλλάξουν.",
            "Fixtures and scores: ESPN, EuroLeague, TheSportsDB. Channels: each club's TV rights for the season and, outside Greece, the leagues' lists of TV partners. Times and channels can change.");
        p("privacy", "Απόρρητο", "Privacy"); p("read", "Προβολή", "Read");
        p("credits", "Πηγές και ευχαριστίες", "Sources and credits");
        p("credits_short", "Από πού έρχονται το πρόγραμμα, τα σκορ και τα κανάλια", "Where fixtures, scores and channels come from");
        p("credits_full",
            "Πρόγραμμα και σκορ: ESPN, EuroLeague, TheSportsDB.\n\n"
            + "Κανάλια στην Ελλάδα: οι οδηγοί προγράμματος MagentaTV και Sport24, το SofaScore και τα τηλεοπτικά δικαιώματα κάθε ομάδας για τη σεζόν.\n\n"
            + "Κανάλια σε άλλες χώρες: οι λίστες τηλεοπτικών συνεργατών που δημοσιεύουν η UEFA, η Premier League, η LaLiga, η Lega Serie A, η Bundesliga, "
            + "η LFP, η Eredivisie, η TFF, το MLS, το NBA και η EuroLeague Basketball· για τη Liga Portugal, οι ανακοινώσεις των ίδιων των καναλιών. Όπου αυτές δεν αναφέρουν κάτι, το Fanela παίρνει τα στοιχεία από τη Wikipedia: %s "
            + "(συντάκτες της Wikipedia, άδεια CC BY-SA 4.0, creativecommons.org/licenses/by-sa/4.0). Ο πίνακας του Fanela που προκύπτει διατίθεται με την ίδια άδεια.\n\n"
            + "Οι ώρες και τα κανάλια μπορεί να αλλάξουν. Γραμματοσειρές: Google Sans και Roboto Condensed (SIL Open Font License / Apache License 2.0· οι άδειές τους ολόκληρες στο τέλος της σελίδας). Εικονίδιο ρυθμίσεων: Material Icons της Google (Apache License 2.0).",
            "Fixtures and scores: ESPN, EuroLeague, TheSportsDB.\n\n"
            + "Channels in Greece: the MagentaTV and Sport24 TV guides, SofaScore, and each club's TV rights for the season.\n\n"
            + "Channels in other countries: the TV partner lists published by UEFA, the Premier League, LaLiga, Lega Serie A, the Bundesliga, "
            + "the LFP, the Eredivisie, the TFF, MLS, the NBA and EuroLeague Basketball; for Liga Portugal, the broadcasters' own announcements. Where they say nothing, Fanela uses Wikipedia: %s "
            + "(by Wikipedia contributors, CC BY-SA 4.0, creativecommons.org/licenses/by-sa/4.0). Fanela's table made from them is shared under the same licence.\n\n"
            + "Times and channels can change. Fonts: Google Sans and Roboto Condensed (SIL Open Font License / Apache License 2.0; their licences in full at the end of this page). Settings icon: Google's Material Icons (Apache License 2.0).");
        p("privacy_short", "Χωρίς λογαριασμό, διαφημίσεις ή παρακολούθηση. Οι επιλογές σου μένουν σε αυτή την τηλεόραση.",
            "No account, no ads, no tracking. Your choices stay on this TV.");
        p("privacy_full", PRIVACY_EL, PRIVACY_EN);
        p("back_to_close", "Πάτα Πίσω για κλείσιμο.", "Press Back to close.");
        p("version", "Έκδοση %s", "Version %s"); p("in_days", "σε %d ημέρες", "in %d days"); p("in_hours", "σε %d ώρες", "in %d hours"); p("in_minutes", "σε %d λεπτά", "in %d minutes"); p("in_minute", "σε 1 λεπτό", "in 1 minute");
        p("updates", "Ενημερώσεις εφαρμογής", "App updates"); p("up_to_date", "Ενημερωμένη", "Up to date");
        p("releases_info", "Ενημερώσεις: εγκατάσταση νέων εκδόσεων από τη σελίδα Releases", "App updates: install new versions from the Releases page");
        p("language_hint", "Τα κείμενα του Fanela· τα ονόματα των ομάδων ακολουθούν", "Fanela's own text; club names follow it");
        p("install_version", "Εγκατάσταση %s", "Install %s"); p("update_available", "Νέα έκδοση στις Ρυθμίσεις", "Update ready in Settings");
        p("update_downloading", "Λήψη της νέας έκδοσης…", "Downloading the update…");
        p("update_failed", "Η ενημέρωση δεν ολοκληρώθηκε. Δοκίμασε ξανά αργότερα.", "The update didn't finish. Try again later.");
        p("update_bad_sig", "Η ενημέρωση απορρίφθηκε: δεν έχει την υπογραφή του Fanela.", "Update rejected: it isn't signed by Fanela.");
        p("yes", "Ενεργό", "On"); p("no", "Ανενεργό", "Off"); p("status", "Κατάσταση", "Status"); p("never", "ποτέ", "never"); p("never_updated", "Δεν έχει ενημερωθεί ακόμη", "Not updated yet");
        p("following", "Ακολουθείς", "Following"); p("not_following", "Δεν ακολουθείς", "Not following");
        p("enable_row", "Για να δεις τη σειρά «%s»: Αρχική οθόνη > Προσαρμογή καναλιών", "To see the \"%s\" row: Home screen > Customise channels");
        p("row_hidden", "%s · δεν είναι στην αρχική οθόνη", "%s · not on the home screen");
        p("row_show", "Προσθήκη", "Add");
        p("src_espn", "Ποδόσφαιρο", "Football"); p("src_basket", "Μπάσκετ", "Basketball");
        p("no_clubs", "Δεν ακολουθείς καμία ομάδα.", "You're not following any clubs yet.");
    }

    private static final Pattern QUARTER = Pattern.compile("Q(\\d)(\\s+.*)?"), OVERTIME = Pattern.compile("OT(\\d*)(\\s+.*)?");

    /** Detail code -> text; raw clocks (67', 90'+3') pass through; basketball clocks are translated. */
    static String detail(String d) {
        if (d == null) return "";
        if (T.containsKey(d)) return t(d);
        if (el()) {
            Matcher q = QUARTER.matcher(d);
            if (q.matches()) return q.group(1) + "ο δεκ." + (q.group(2) == null ? "" : q.group(2));
            Matcher o = OVERTIME.matcher(d);
            if (o.matches()) return "Παράταση" + (o.group(1).isEmpty() ? "" : " " + o.group(1)) + (o.group(2) == null ? "" : o.group(2));
        }
        return d;
    }

    static String comp(String c) {
        if (c == null) return "";
        if (!el() && !greekViewer && ABROAD.containsKey(c)) return ABROAD.get(c);  // "Super League" alone means Greece only there
        return T.containsKey(c) ? t(c) : c;
    }

    /** English names of the Greek competitions for viewers outside Greece and Cyprus. */
    private static final Map<String, String> ABROAD = new HashMap<>();
    static {
        ABROAD.put("gre.1", "Greek Super League"); ABROAD.put("gbl", "Greek Basket League");
        ABROAD.put("gbl.cup", "Greek Basketball Cup"); ABROAD.put("gbl.super_cup", "Greek Basketball Super Cup");
    }

    // ---------- team names ----------
    private static final Map<String, String> GR = new HashMap<>();
    private static final Map<String, String> EN = new HashMap<>();  // Greek name (as a key) -> English, for Greek-only sources
    static {
        String[][] n = {{"Olympiacos", "Ολυμπιακός"}, {"Olympiacos Piraeus", "Ολυμπιακός"}, {"Olympiacos BC", "Ολυμπιακός"},
            {"PAOK", "ΠΑΟΚ"}, {"PAOK BC", "ΠΑΟΚ"}, {"PAOK Thessaloniki", "ΠΑΟΚ"}, {"AEK Athens", "ΑΕΚ"}, {"AEK BC", "ΑΕΚ"}, {"AEK", "ΑΕΚ"},
            {"Panathinaikos", "Παναθηναϊκός"}, {"Panathinaikos BC", "Παναθηναϊκός"}, {"Panathinaikos AKTOR Athens", "Παναθηναϊκός"},
            {"Aris", "Άρης"}, {"Aris BC", "Άρης"}, {"Aris Thessaloniki", "Άρης"}, {"OFI Crete", "ΟΦΗ"}, {"OFI", "ΟΦΗ"}, {"Atromitos", "Ατρόμητος"},
            {"Levadiakos", "Λεβαδειακός"}, {"Kalamata", "Καλαμάτα"}, {"Asteras Tripoli", "Αστέρας Τρ."}, {"Asteras Trip", "Αστέρας Τρ."},
            {"Iraklis", "Ηρακλής"}, {"Panetolikos", "Παναιτωλικός"}, {"Volos NFC", "Βόλος"}, {"Volos", "Βόλος"},
            {"Kifisia", "Κηφισιά"}, {"Panserraikos", "Πανσερραϊκός"}, {"Lamia", "Λαμία"}, {"Athens Kallithea", "Καλλιθέα"},
            {"Larissa", "Λάρισα"}, {"AEL Larissa", "ΑΕΛ"}, {"AEL", "ΑΕΛ"}, {"Maroussi", "Μαρούσι"}, {"Peristeri", "Περιστέρι"},
            {"Promitheas Patras", "Προμηθέας"}, {"Promitheas", "Προμηθέας"}, {"Kolossos Rodou", "Κολοσσός"}, {"Kolossos", "Κολοσσός"},
            {"Lavrio", "Λαύριο"}, {"Karditsa", "Καρδίτσα"}, {"ASK Karditsas", "Καρδίτσα"}, {"Panionios", "Πανιώνιος"}, {"Apollon Patras", "Απόλλων Π."},
            {"Mykonos", "Μύκονος"}, {"AO Mykonou", "Μύκονος"}, {"Karditsa Iaponiki", "Καρδίτσα"},
            {"Vikos", "Βίκος"}, {"Marko", "Μαρκό"}, {"AEL Novibet", "ΑΕΛ"}, {"Vikos Falcons", "Βίκος"}, {"Doxa Lefkadas", "Δόξα Λευκάδας"}, {"Psychiko", "Ψυχικό"},
            {"Panathinaikos AKTOR", "Παναθηναϊκός"}, {"Aris Midea", "Άρης"}, {"Kolossos H Hotels", "Κολοσσός"}, {"Elefsina", "Ελευσίνα"},
            {"Rethymno", "Ρέθυμνο"}, {"Ifaistos Limnou", "Ήφαιστος Λήμνου"}, {"Iraklis BC", "Ηρακλής"}, {"PAS Giannina", "ΠΑΣ Γιάννινα"}, {"Ionikos", "Ιωνικός"},
            {"Apollon Smyrnis", "Απόλλων Σμ."}, {"Xanthi", "Ξάνθη"}, {"Ergotelis", "Εργοτέλης"}, {"Chania", "Χανιά"},
            {"Stade Rennais", "Ρεν"}, {"AC Milan", "Μίλαν"}, {"NK Celje", "Τσέλιε"}, {"Real Madrid", "Ρεάλ"}, {"Barcelona", "Μπαρτσελόνα"},
            {"FC Barcelona", "Μπαρτσελόνα"}, {"Bayern Munich", "Μπάγερν"}, {"Liverpool", "Λίβερπουλ"}, {"Arsenal", "Άρσεναλ"},
            {"Manchester City", "Μάντσεστερ Σίτι"}, {"Manchester United", "Μάντσεστερ Γ."}, {"Chelsea", "Τσέλσι"},
            {"Tottenham Hotspur", "Τότεναμ"}, {"Juventus", "Γιουβέντους"}, {"Internazionale", "Ίντερ"}, {"Napoli", "Νάπολι"},
            {"AS Roma", "Ρόμα"}, {"Lazio", "Λάτσιο"}, {"Atalanta", "Αταλάντα"}, {"Atletico Madrid", "Ατλέτικο"}, {"Sevilla", "Σεβίλλη"},
            {"Villarreal", "Βιγιαρεάλ"}, {"Real Betis", "Μπέτις"}, {"Paris Saint-Germain", "Παρί Σ.Ζ."}, {"Marseille", "Μαρσέιγ"},
            {"Lyon", "Λιόν"}, {"Monaco", "Μονακό"}, {"Lille", "Λιλ"}, {"Borussia Dortmund", "Ντόρτμουντ"}, {"Bayer Leverkusen", "Λεβερκούζεν"},
            {"RB Leipzig", "Λειψία"}, {"Benfica", "Μπενφίκα"}, {"FC Porto", "Πόρτο"}, {"Sporting CP", "Σπόρτινγκ"},
            {"Ajax Amsterdam", "Άγιαξ"}, {"PSV Eindhoven", "Αϊντχόφεν"}, {"Feyenoord Rotterdam", "Φέγενορντ"}, {"Galatasaray", "Γαλατασαράι"},
            {"Fenerbahce", "Φενέρμπαχτσε"}, {"Besiktas", "Μπεσίκτας"}, {"Celtic", "Σέλτικ"}, {"Rangers", "Ρέιντζερς"},
            {"Club Brugge", "Μπριζ"}, {"Anderlecht", "Άντερλεχτ"}, {"Red Star Belgrade", "Ερυθρός Αστέρας"}, {"Crvena Zvezda", "Ερυθρός Αστέρας"},
            {"Dinamo Zagreb", "Ντιναμό Ζ."}, {"Shakhtar Donetsk", "Σαχτάρ"}, {"Slavia Prague", "Σλάβια Πράγας"},
            {"Sparta Prague", "Σπάρτα Πράγας"}, {"Ferencvaros", "Φερεντσβάρος"}, {"Young Boys", "Γιουνγκ Μπόις"},
            {"FC Copenhagen", "Κοπεγχάγη"}, {"Maccabi Tel-Aviv", "Μακάμπι"}, {"APOEL Nicosia", "ΑΠΟΕΛ"}, {"Omonia Nicosia", "Ομόνοια"},
            {"Pafos FC", "Πάφος"}, {"AEK Larnaca", "ΑΕΚ Λάρνακας"},
            // EuroLeague / EuroCup short names (abbreviatedName)
            {"Milan", "Αρμάνι Μιλάνο"}, {"EA7 Emporio Armani Milan", "Αρμάνι Μιλάνο"}, {"Dubai", "Ντουμπάι"}, {"Dubai Basketball", "Ντουμπάι"},
            {"Maccabi", "Μακάμπι"}, {"Maccabi Tel Aviv", "Μακάμπι"}, {"Anadolu Efes", "Εφές"}, {"Efes", "Εφές"}, {"Partizan", "Παρτίζαν"},
            {"Zalgiris", "Ζαλγκίρις"}, {"Zalgiris Kaunas", "Ζαλγκίρις"}, {"Bayern", "Μπάγερν"}, {"Virtus", "Βίρτους"},
            {"Virtus Bologna", "Βίρτους"}, {"Baskonia", "Μπασκόνια"}, {"Valencia", "Βαλένθια"}, {"Valencia Basket", "Βαλένθια"},
            {"ASVEL", "Βιλερμπάν"}, {"LDLC ASVEL", "Βιλερμπάν"}, {"Paris", "Παρί"}, {"Paris Basketball", "Παρί"}, {"Hapoel", "Χάποελ"},
            {"Hapoel Tel Aviv", "Χάποελ Τελ Αβίβ"}, {"Hapoel TLV", "Χάποελ Τελ Αβίβ"}, {"Hapoel Jerusalem", "Χάποελ Ιερ."},
            {"Hapoel JLM", "Χάποελ Ιερ."}, {"Monaco Basket", "Μονακό"}, {"AS Monaco", "Μονακό"}, {"Fenerbahce Beko", "Φενέρμπαχτσε"},
            {"Real", "Ρεάλ"}, {"Barca", "Μπαρτσελόνα"}, {"Crvena zvezda", "Ερυθρός Αστέρας"}, {"Zvezda", "Ερυθρός Αστέρας"},
            {"Riga Zelli", "Ρίγα Ζέλι"}, {"Balkan", "Μπότεβγκραντ"}, {"Turk Telekom", "Τουρκ Τέλεκομ"}, {"Bahcesehir", "Μπαχτσεσεχίρ"},
            {"Cedevita Olimpija", "Τσεντεβίτα"}, {"Ulm", "Ουλμ"}, {"Ratiopharm Ulm", "Ουλμ"}, {"Trento", "Τρέντο"}, {"Joventut", "Μπανταλόνα"},
            {"Gran Canaria", "Γκραν Κανάρια"}, {"Lietkabelis", "Λιετκαμπέλις"}, {"Hamburg", "Αμβούργο"}, {"Bourg", "Μπουρ"},
            {"Buducnost", "Μπούντουτσνοστ"}, {"U-BT Cluj", "Κλουζ"}, {"Venezia", "Βενέτσια"}, {"Reyer Venezia", "Βενέτσια"},
            {"Beşiktaş", "Μπεσίκτας"}, {"Besiktas Fibabanka", "Μπεσίκτας"}, {"Manresa", "Μανρέσα"}, {"Wolves", "Γουλβς"},
            {"Slask", "Σλασκ"}, {"Ankara", "Άγκυρα"}, {"Neptunas", "Νεπτούνας"}, {"Trapani", "Τράπανι"}, {"Tenerife", "Τενερίφη"}};
        // the whole Premier League in Greek, as the Greek sports press writes it, so a Greek grid never mixes alphabets
        String[][] pl = {
            {"Aston Villa", "Άστον Βίλα"}, {"Brentford", "Μπρέντφορντ"}, {"Brighton & Hove Albion", "Μπράιτον"},
            {"Coventry City", "Κόβεντρι"}, {"Crystal Palace", "Κρίσταλ Πάλας"}, {"Everton", "Έβερτον"}, {"Fulham", "Φούλαμ"},
            {"Hull City", "Χαλ"}, {"Ipswich Town", "Ίπσουιτς"}, {"Leeds United", "Λιντς"}, {"Newcastle United", "Νιούκαστλ"},
            {"Nottingham Forest", "Νότιγχαμ Φόρεστ"}, {"Sunderland", "Σάντερλαντ"}, {"AFC Bournemouth", "Μπόρνμουθ"},
            {"West Ham United", "Γουέστ Χαμ"}, {"Wolverhampton Wanderers", "Γουλβς"}, {"Burnley", "Μπέρνλι"},
            {"Manchester United", "Μάντσεστερ Γιουνάιτεντ"}, {"Manchester City", "Μάντσεστερ Σίτι"}};
        for (String[] x : pl) GR.put(x[0], x[1]);
        for (String[] x : n) {
            if (GR.containsKey(x[0]) && x[0].startsWith("Manchester")) continue;  // the full names above win
            GR.put(x[0], x[1]);
            String k = Cards.key(x[1]);
            if (!EN.containsKey(k)) EN.put(k, x[0]);
        }
        // Greek back to English for the Premier League only where the list above has nothing ("Γουλβς" stays Wolves,
        // the EuroCup basketball club, as before)
        for (String[] x : pl) { String k = Cards.key(x[1]); if (!EN.containsKey(k)) EN.put(k, x[0]); }
        // every other shipped league in Greek too (after the list above, so these win), so a Greek grid never mixes
        // alphabets. MLS, the Brasileirão, the Liga Profesional and the Saudi Pro League stay in Latin letters as a whole:
        // the Greek press has no settled forms for most of their clubs.
        String[][] world = {
            // LaLiga
            {"Alavés", "Αλαβές"}, {"Athletic Club", "Αθλέτικ Μπιλμπάο"}, {"Atlético Madrid", "Ατλέτικο Μαδρίτης"},
            {"Atletico Madrid", "Ατλέτικο Μαδρίτης"}, {"Celta Vigo", "Θέλτα"}, {"Deportivo", "Ντεπορτίβο"}, {"Elche", "Έλτσε"},
            {"Espanyol", "Εσπανιόλ"}, {"Getafe", "Χετάφε"}, {"Levante", "Λεβάντε"}, {"Málaga", "Μάλαγα"}, {"Osasuna", "Οσασούνα"},
            {"Racing Santander", "Ράσινγκ Σανταντέρ"}, {"Rayo Vallecano", "Ράγιο Βαγιεκάνο"}, {"Real Sociedad", "Ρεάλ Σοσιεδάδ"},
            {"Mallorca", "Μαγιόρκα"}, {"Girona", "Τζιρόνα"}, {"Real Oviedo", "Οβιέδο"}, {"Las Palmas", "Λας Πάλμας"},
            {"Valladolid", "Βαγιαδολίδ"}, {"Leganés", "Λεγανές"},
            // Serie A
            {"Bologna", "Μπολόνια"}, {"Cagliari", "Κάλιαρι"}, {"Como", "Κόμο"}, {"Fiorentina", "Φιορεντίνα"}, {"Frosinone", "Φροζινόνε"},
            {"Genoa", "Τζένοα"}, {"Lecce", "Λέτσε"}, {"Monza", "Μόντσα"}, {"Parma", "Πάρμα"}, {"Sassuolo", "Σασουόλο"},
            {"Torino", "Τορίνο"}, {"Udinese", "Ουντινέζε"}, {"Hellas Verona", "Βερόνα"}, {"Empoli", "Έμπολι"}, {"Pisa", "Πίζα"},
            {"Cremonese", "Κρεμονέζε"}, {"Venezia", "Βενέτσια"},
            // Bundesliga
            {"1. FC Union Berlin", "Ουνιόν Βερολίνου"}, {"Borussia Mönchengladbach", "Μπορούσια Μένχενγκλαντμπαχ"},
            {"Eintracht Frankfurt", "Άιντραχτ Φρανκφούρτης"}, {"FC Augsburg", "Άουγκσμπουργκ"}, {"FC Cologne", "Κολωνία"},
            {"Hamburg SV", "Αμβούργο"}, {"Mainz", "Μάιντς"}, {"SC Freiburg", "Φράιμπουργκ"}, {"SC Paderborn 07", "Πάντερμπορν"},
            {"SV Elversberg", "Έλφερσμπεργκ"}, {"Schalke 04", "Σάλκε"}, {"TSG Hoffenheim", "Χοφενχάιμ"}, {"VfB Stuttgart", "Στουτγκάρδη"},
            {"Werder Bremen", "Βέρντερ Βρέμης"}, {"VfL Wolfsburg", "Βόλφσμπουργκ"}, {"1. FC Heidenheim 1846", "Χάιντενχαϊμ"},
            {"St. Pauli", "Σανκτ Πάουλι"}, {"VfL Bochum", "Μπόχουμ"}, {"Holstein Kiel", "Κίελο"},
            // Ligue 1
            {"AJ Auxerre", "Οσέρ"}, {"Angers", "Ανζέ"}, {"Brest", "Μπρεστ"}, {"Le Havre AC", "Χάβρη"}, {"Le Mans", "Λε Μαν"},
            {"Lens", "Λανς"}, {"Lorient", "Λοριάν"}, {"Nice", "Νις"}, {"Strasbourg", "Στρασβούργο"}, {"Toulouse", "Τουλούζ"},
            {"Troyes", "Τρουά"}, {"Paris FC", "Παρί FC"}, {"Nantes", "Ναντ"}, {"Metz", "Μετς"}, {"Montpellier", "Μονπελιέ"},
            {"Reims", "Ρεμς"}, {"Saint-Etienne", "Σεντ Ετιέν"},
            // Liga Portugal
            {"Académico de Viseu", "Ακαδέμικο Βιζέου"}, {"Alverca", "Αλβέρκα"}, {"Arouca", "Αρούκα"}, {"Braga", "Μπράγκα"},
            {"C.D. Nacional", "Νασιονάλ"}, {"Casa Pia", "Κάζα Πία"}, {"Estoril", "Εστορίλ"}, {"Estrela", "Εστρέλα"},
            {"FC Famalicao", "Φαμαλικάο"}, {"Gil Vicente", "Ζιλ Βιθέντε"}, {"Maritimo", "Μαρίτιμο"}, {"Moreirense", "Μορεϊρένσε"},
            {"Rio Ave", "Ρίο Άβε"}, {"Santa Clara", "Σάντα Κλάρα"}, {"Vitória de Guimaraes", "Γκιμαράες"}, {"AVS", "AVS"},
            {"Tondela", "Τοντέλα"},
            // Eredivisie
            {"ADO Den Haag", "Ντεν Χάαγκ"}, {"AZ Alkmaar", "Άλκμααρ"}, {"Excelsior", "Εξέλσιορ"}, {"FC Groningen", "Χρόνινγκεν"},
            {"FC Twente", "Τβέντε"}, {"FC Utrecht", "Ουτρέχτη"}, {"Fortuna Sittard", "Φορτούνα Σιτάρντ"},
            {"Go Ahead Eagles", "Γκόου Αχέντ Ιγκλς"}, {"Heerenveen", "Χέρενφεν"}, {"NEC Nijmegen", "Νάιμεχεν"},
            {"PEC Zwolle", "Ζβόλε"}, {"SC Cambuur", "Κάμπουρ"}, {"Sparta Rotterdam", "Σπάρτα Ρότερνταμ"}, {"Telstar", "Τέλσταρ"},
            {"Willem II", "Βίλεμ II"}, {"NAC Breda", "Μπρέντα"}, {"Heracles Almelo", "Χεράκλες"}, {"Volendam", "Φόλενταμ"},
            // Süper Lig
            {"Alanyaspor", "Αλάνιασπορ"}, {"Amed SFK", "Άμεντ"}, {"Caykur Rizespor", "Ριζέσπορ"}, {"Erzurum BB", "Ερζουρούμ"},
            {"Eyupspor", "Εγιούπσπορ"}, {"Gaziantep FK", "Γκαζιαντέπ"}, {"Genclerbirligi", "Γκεντζλερμπιρλιγί"}, {"Goztepe", "Γκεζτεπέ"},
            {"Istanbul Basaksehir", "Μπασακσεχίρ"}, {"Kasimpasa", "Κασίμπασα"}, {"Kocaelispor", "Κοτζαέλισπορ"},
            {"Konyaspor", "Κόνιασπορ"}, {"Samsunspor", "Σαμσουνσπόρ"}, {"Trabzonspor", "Τραμπζονσπόρ"}, {"Çorum FK", "Τσορούμ"},
            {"Antalyaspor", "Αντάλιασπορ"}, {"Kayserispor", "Καϊσέρισπορ"}, {"Fatih Karagümrük", "Καραγκιουμρούκ"},
            // the European cups' other clubs
            {"Bodo/Glimt", "Μπόντο/Γκλιμτ"}, {"LASK Linz", "ΛΑΣΚ Λιντς"}, {"Sabah FK", "Σαμπάχ"}, {"Slovan Bratislava", "Σλόβαν Μπρατισλάβας"},
            {"Viking FK", "Βίκινγκ"}, {"Ararat-Armenia", "Αραράτ Αρμένια"}, {"Hapoel Be'er", "Χάποελ Μπερ Σεβά"},
            {"Hapoel Be'er Sheva", "Χάποελ Μπερ Σεβά"}, {"Jagiellonia Bialystok", "Γιαγκελόνια"}, {"Lech Poznan", "Λεχ Πόζναν"},
            {"Levski Sofia", "Λέφσκι Σόφιας"}, {"Lillestrom", "Λίλεστρεμ"}, {"RB Salzburg", "Ζάλτσμπουργκ"},
            {"SK Sturm Graz", "Στουρμ Γκρατς"}, {"Torreense", "Τορεένσε"}, {"Union St.-Gilloise", "Ουνιόν Σεν Ζιλουάζ"},
            {"Viktoria Plzen", "Βικτόρια Πλζεν"}, {"AGF", "Ορχούς"}, {"Borac Banja Luka", "Μπόρατς Μπάνια Λούκα"},
            {"CSKA Sofia", "ΤΣΣΚΑ Σόφιας"}, {"CSU Craiova", "Κραϊόβα"}, {"Egnatia", "Εγνατία"}, {"F.C. København", "Κοπεγχάγη"},
            {"FC Lugano", "Λουγκάνο"}, {"FC Midtjylland", "Μίντιλαντ"}, {"FC Nordsjælland", "Νόρσελαντ"}, {"FC Thun", "Τουν"},
            {"Hajduk Split", "Χάιντουκ Σπλιτ"}, {"Heart of Midlothian", "Χαρτς"}, {"Iberia 1999", "Ιβέρια 1999"},
            {"Inter D'Escaldes", "Ίντερ Εσκάλδες"}, {"Jablonec", "Γιάμπλονετς"}, {"KAA Gent", "Γάνδη"},
            {"Kairat Almaty", "Καϊράτ Αλμάτι"}, {"Kauno Zalgiris", "Κάουνο Ζαλγκίρις"}, {"KuPS Kuopio", "ΚουΠΣ"},
            {"Lincoln Red Imps", "Λίνκολν Ρεντ Ιμπς"}, {"Mjällby AIF", "Μιέλμπι"}, {"Pafos", "Πάφος"}, {"Riga FC", "Ρίγα"},
            {"SK Brann", "Μπραν"}, {"Sint-Truidense", "Σεν Τρόιντεν"}, {"Qarabag FK", "Καραμπάχ"}, {"Olympique Lyonnais", "Λιόν"},
            // the NBA, as the Greek press writes it
            {"Atlanta Hawks", "Ατλάντα Χοκς"}, {"Boston Celtics", "Βοστώνη Σέλτικς"}, {"Brooklyn Nets", "Μπρούκλιν Νετς"},
            {"Charlotte Hornets", "Σάρλοτ Χόρνετς"}, {"Chicago Bulls", "Σικάγο Μπουλς"}, {"Cleveland Cavaliers", "Κλίβελαντ Καβαλίερς"},
            {"Dallas Mavericks", "Ντάλας Μάβερικς"}, {"Denver Nuggets", "Ντένβερ Νάγκετς"}, {"Detroit Pistons", "Ντιτρόιτ Πίστονς"},
            {"Golden State Warriors", "Γκόλντεν Στέιτ Γουόριορς"}, {"Houston Rockets", "Χιούστον Ρόκετς"},
            {"Indiana Pacers", "Ιντιάνα Πέισερς"}, {"LA Clippers", "Λος Άντζελες Κλίπερς"}, {"Los Angeles Lakers", "Λος Άντζελες Λέικερς"},
            {"Memphis Grizzlies", "Μέμφις Γκρίζλις"}, {"Miami Heat", "Μαϊάμι Χιτ"}, {"Milwaukee Bucks", "Μιλγουόκι Μπακς"},
            {"Minnesota Timberwolves", "Μινεσότα Τίμπεργουλβς"}, {"New Orleans Pelicans", "Νέα Ορλεάνη Πέλικανς"},
            {"New York Knicks", "Νέα Υόρκη Νικς"}, {"Oklahoma City Thunder", "Οκλαχόμα Σίτι Θάντερ"}, {"Orlando Magic", "Ορλάντο Μάτζικ"},
            {"Philadelphia 76ers", "Φιλαδέλφεια Σίξερς"}, {"Phoenix Suns", "Φοίνιξ Σανς"}, {"Portland Trail Blazers", "Πόρτλαντ Μπλέιζερς"},
            {"Sacramento Kings", "Σακραμέντο Κινγκς"}, {"San Antonio Spurs", "Σαν Αντόνιο Σπερς"}, {"Toronto Raptors", "Τορόντο Ράπτορς"},
            {"Utah Jazz", "Γιούτα Τζαζ"}, {"Washington Wizards", "Ουάσιγκτον Ουίζαρντς"},
            // the EuroCup's other clubs (EuroLeague abbreviatedName)
            {"BOSNA", "Μπόσνα"}, {"Buducnost VOLI", "Μπούντουτσνοστ"}, {"Burgos", "Μπούργος"}, {"Cedevita Olimp", "Τσεντεβίτα"},
            {"Chemnitz", "Κέμνιτς"}, {"Cosea JL Bourg", "Μπουρ"}, {"Derthona", "Τορτόνα"}, {"K&U Manresa", "Μανρέσα"},
            {"LL Tenerife", "Τενερίφη"}, {"Le Mans Sarthe", "Λε Μαν"}, {"London", "Λόντον Λάιονς"}, {"London Lions", "Λόντον Λάιονς"},
            {"Maxima Roma", "Μάξιμα Ρόμα"}, {"Roma", "Ρόμα"}, {"Reyer Venice", "Βενέτσια"}, {"Rostock", "Ρόστοκ"},
            {"Siauliai", "Σιαουλιάι"}, {"Skyliners", "Φρανκφούρτη"}, {"Tofas Bursa", "Τόφας"}};
        for (String[] x : world) {
            GR.put(x[0], x[1]);
            String k = Cards.key(x[1]);
            if (!EN.containsKey(k)) EN.put(k, x[0]);
        }
        EN.put(Cards.key("Αστέρας"), "Asteras Tripoli");
        // full Greek names the TV guides use for basketball clubs
        String[][] full = {{"Βίκος Ιωαννίνων", "Vikos Falcons"}, {"ΑΣΚ Καρδίτσας", "Karditsa"}, {"Καρδίτσα", "Karditsa"},
            {"Κολοσσός Ρόδου", "Kolossos Rodou"}, {"Προμηθέας Πάτρας", "Promitheas Patras"}, {"Απόλλων Πάτρας", "Apollon Patras"},
            {"Ιωνικός Νικαίας", "Ionikos"}, {"Δόξα Λευκάδας", "Doxa Lefkadas"}, {"Ψυχικό", "Psychiko"}, {"Ελευσίνα", "Elefsina"},
            {"Πανιώνιος", "Panionios"}, {"Λαύριο", "Lavrio"}, {"Περιστέρι", "Peristeri"}, {"Μαρούσι", "Maroussi"}, {"Μύκονος", "Mykonos"}};
        for (String[] f : full) EN.put(Cards.key(f[0]), f[1]);
        EN.put(Cards.key("Ηρακλής"), "Iraklis"); EN.put(Cards.key("ΑΕΚ"), "AEK"); EN.put(Cards.key("ΠΑΟΚ"), "PAOK");
        EN.put(Cards.key("Ολυμπιακός"), "Olympiacos"); EN.put(Cards.key("Παναθηναϊκός"), "Panathinaikos"); EN.put(Cards.key("Άρης"), "Aris");
    }

    private static final Pattern SUFFIX = Pattern.compile("(?i)\\s+(B\\.?C\\.?|F\\.?C\\.?|Athens|Piraeus|Thessaloniki|Basket(ball)?)$");

    /** Greek name for a raw (English) team name; already-Greek names and unknown names pass through. */
    static String grName(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "?";
        String r = raw.trim();
        String g = GR.get(r);
        if (g != null) return g;
        String bare = r;
        for (int i = 0; i < 3; i++) { String b = SUFFIX.matcher(bare).replaceAll("").trim(); if (b.equals(bare)) break; bare = b; }
        g = GR.get(bare);
        if (g != null) return g;
        if (r.startsWith("Olympiacos") || r.startsWith("Olympiakos")) return "Ολυμπιακός";
        if (r.startsWith("Panathinaikos")) return "Παναθηναϊκός";
        if (r.startsWith("Asteras")) return "Αστέρας Τρ.";
        return r;
    }

    /** English name for a Greek-only name (Sport24 titles); English names pass through. */
    static String enName(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "?";
        String r = raw.trim();
        // the feeds' "ASK Karditsas (BC)" is Karditsa everywhere, as fans and the league say it (cards, titles, Settings)
        if (r.matches("(?i)ASK Karditsas?( B\\.?C\\.?)?")) return "Karditsa";
        if (!r.matches(".*[\\u0370-\\u03FF].*")) return r;
        String e = EN.get(Cards.key(r));
        if (e != null) return e;
        // "ΟΛΥΜΠΙΑΚΟΣ ΣΦΠ" is Olympiacos, but "ΟΛΥΜΠΙΑΚΟΣ ΒΟΛΟΥ" is another club: the first word only counts
        // when every other word just describes the same club
        String[] w = Cards.key(r).split("\\s+");
        e = EN.get(w[0]);
        if (e == null) return r;
        for (int i = 1; i < w.length; i++) if (!SAME_CLUB.contains(w[i])) return r;
        return e;
    }

    private static final java.util.Set<String> SAME_CLUB = new java.util.HashSet<>(java.util.Arrays.asList(
        "ΣΦΠ", "ΠΕΙΡΑΙΩΣ", "ΘΕΣΣΑΛΟΝΙΚΗΣ", "ΑΘΗΝΩΝ", "ΤΡΙΠΟΛΗΣ", "ΚΑΕ", "ΠΑΕ", "ΒΣ", "FC", "BC", "ΠΓΣ", "ΓΣ", "ΑΟ", "ΑΣ"));

    private static final Pattern BC = Pattern.compile("(?i)\\s+B\\.?C\\.?$");

    static String team(String raw) { return BC.matcher(el() ? grName(raw) : enName(raw)).replaceAll(""); }

    /**
     * The name on a match card, where space is tight: the form fans use ("AEK", "Man City"), so one club reads the same
     * on its football and basketball cards. Everywhere else (titles, Settings) the full name stays.
     */
    /** The short form of a name already in the current language (club tiles in Settings). */
    static String shortName(String name) {
        String s = SHORT.get(name);
        return s != null ? s : name;
    }

    static String shortTeam(String raw) {
        String n = team(raw);
        String s = SHORT.get(n);
        return s != null ? s : n;
    }

    private static final Map<String, String> SHORT = new HashMap<>();
    static {
        String[][] pairs = {
            {"AEK Athens", "AEK"}, {"Olympiacos Piraeus", "Olympiacos"}, {"PAOK Thessaloniki", "PAOK"},
            {"Panathinaikos Athens", "Panathinaikos"}, {"Aris Thessaloniki", "Aris"}, {"ASK Karditsas", "Karditsa"},
            {"Manchester United", "Man United"}, {"Manchester City", "Man City"}, {"Tottenham Hotspur", "Spurs"},
            {"Newcastle United", "Newcastle"}, {"Nottingham Forest", "Nott'm Forest"}, {"Brighton & Hove Albion", "Brighton"},
            {"AFC Bournemouth", "Bournemouth"}, {"Wolverhampton Wanderers", "Wolves"}, {"West Ham United", "West Ham"},
            {"Leeds United", "Leeds"}, {"Sheffield United", "Sheffield Utd"}, {"Paris Saint-Germain", "PSG"},
            {"Bayern Munich", "Bayern"}, {"Borussia Dortmund", "Dortmund"}, {"Bayer Leverkusen", "Leverkusen"},
            {"Atletico Madrid", "Atlético"}, {"Atlético Madrid", "Atlético"}, {"Internazionale", "Inter"},
            {"Dubai Basketball", "Dubai"}, {"Maccabi Tel Aviv", "Maccabi"},
            {"Μάντσεστερ Γιουνάιτεντ", "Γιουνάιτεντ"}, {"Μάντσεστερ Σίτι", "Σίτι"}, {"Νότιγχαμ Φόρεστ", "Φόρεστ"},
            // long names elsewhere: the form fans use
            {"Borussia Mönchengladbach", "Gladbach"}, {"Μπορούσια Μένχενγκλαντμπαχ", "Γκλάντμπαχ"},
            {"Eintracht Frankfurt", "Frankfurt"}, {"Άιντραχτ Φρανκφούρτης", "Άιντραχτ"}, {"1. FC Union Berlin", "Union Berlin"},
            {"Ουνιόν Βερολίνου", "Ουνιόν"}, {"Βέρντερ Βρέμης", "Βέρντερ"}, {"Ατλέτικο Μαδρίτης", "Ατλέτικο"},
            {"Αθλέτικ Μπιλμπάο", "Αθλέτικ"}, {"Ράσινγκ Σανταντέρ", "Ράσινγκ"}, {"Ράγιο Βαγιεκάνο", "Ράγιο"},
            {"Ρεάλ Σοσιεδάδ", "Σοσιεδάδ"}, {"Ακαδέμικο Βιζέου", "Ακαδέμικο"}, {"Académico de Viseu", "Académico"},
            {"Vitória de Guimaraes", "Vitória SC"}, {"Γκόου Αχέντ Ιγκλς", "Γκόου Αχέντ"}, {"Φορτούνα Σιτάρντ", "Φορτούνα"},
            {"Σπάρτα Ρότερνταμ", "Σπάρτα"}, {"Ουνιόν Σεν Ζιλουάζ", "Σεν Ζιλουάζ"}, {"Union St.-Gilloise", "Union SG"},
            {"Λίνκολν Ρεντ Ιμπς", "Λίνκολν"}, {"Μπόρατς Μπάνια Λούκα", "Μπόρατς"}, {"Borac Banja Luka", "Borac"},
            {"Heart of Midlothian", "Hearts"}, {"Istanbul Basaksehir", "Başakşehir"}, {"Σλόβαν Μπρατισλάβας", "Σλόβαν"},
            {"Jagiellonia Bialystok", "Jagiellonia"}, {"Γκόλντεν Στέιτ Γουόριορς", "Γουόριορς"},
            {"Athletic Club", "Athletic"}, {"Deportivo Alavés", "Alavés"}, {"C.D. Nacional", "Nacional"},
            // MLS: the names fans and the league use, without "FC" / "SC" tails
            {"Atlanta United FC", "Atlanta United"}, {"Chicago Fire FC", "Chicago Fire"}, {"Houston Dynamo FC", "Houston Dynamo"},
            {"Minnesota United FC", "Minnesota United"}, {"Orlando City SC", "Orlando City"}, {"Inter Miami CF", "Inter Miami"},
            {"New York City FC", "NYCFC"}, {"New England Revolution", "New England"}, {"Seattle Sounders FC", "Seattle Sounders"},
            {"St. Louis CITY SC", "St. Louis City"}, {"Vancouver Whitecaps", "Whitecaps"}, {"Sporting Kansas City", "Sporting KC"},
            // the NBA: the nickname, as fans say it
            {"Atlanta Hawks", "Hawks"}, {"Boston Celtics", "Celtics"}, {"Brooklyn Nets", "Nets"}, {"Charlotte Hornets", "Hornets"},
            {"Chicago Bulls", "Bulls"}, {"Cleveland Cavaliers", "Cavaliers"}, {"Dallas Mavericks", "Mavericks"},
            {"Denver Nuggets", "Nuggets"}, {"Detroit Pistons", "Pistons"}, {"Golden State Warriors", "Warriors"},
            {"Houston Rockets", "Rockets"}, {"Indiana Pacers", "Pacers"}, {"LA Clippers", "Clippers"}, {"Los Angeles Lakers", "Lakers"},
            {"Memphis Grizzlies", "Grizzlies"}, {"Miami Heat", "Heat"}, {"Milwaukee Bucks", "Bucks"},
            {"Minnesota Timberwolves", "Timberwolves"}, {"New Orleans Pelicans", "Pelicans"}, {"New York Knicks", "Knicks"},
            {"Oklahoma City Thunder", "Thunder"}, {"Orlando Magic", "Magic"}, {"Philadelphia 76ers", "76ers"}, {"Phoenix Suns", "Suns"},
            {"Portland Trail Blazers", "Trail Blazers"}, {"Sacramento Kings", "Kings"}, {"San Antonio Spurs", "Spurs"},
            {"Toronto Raptors", "Raptors"}, {"Utah Jazz", "Jazz"}, {"Washington Wizards", "Wizards"},
            {"Ατλάντα Χοκς", "Χοκς"}, {"Βοστώνη Σέλτικς", "Σέλτικς"}, {"Μπρούκλιν Νετς", "Νετς"}, {"Σάρλοτ Χόρνετς", "Χόρνετς"},
            {"Σικάγο Μπουλς", "Μπουλς"}, {"Κλίβελαντ Καβαλίερς", "Καβαλίερς"}, {"Ντάλας Μάβερικς", "Μάβερικς"},
            {"Ντένβερ Νάγκετς", "Νάγκετς"}, {"Ντιτρόιτ Πίστονς", "Πίστονς"}, {"Χιούστον Ρόκετς", "Ρόκετς"},
            {"Ιντιάνα Πέισερς", "Πέισερς"}, {"Λος Άντζελες Κλίπερς", "Κλίπερς"}, {"Λος Άντζελες Λέικερς", "Λέικερς"},
            {"Μέμφις Γκρίζλις", "Γκρίζλις"}, {"Μαϊάμι Χιτ", "Χιτ"}, {"Μιλγουόκι Μπακς", "Μπακς"},
            {"Μινεσότα Τίμπεργουλβς", "Τίμπεργουλβς"}, {"Νέα Ορλεάνη Πέλικανς", "Πέλικανς"}, {"Νέα Υόρκη Νικς", "Νικς"},
            {"Οκλαχόμα Σίτι Θάντερ", "Θάντερ"}, {"Ορλάντο Μάτζικ", "Μάτζικ"}, {"Φιλαδέλφεια Σίξερς", "Σίξερς"}, {"Φοίνιξ Σανς", "Σανς"},
            {"Πόρτλαντ Μπλέιζερς", "Μπλέιζερς"}, {"Σακραμέντο Κινγκς", "Κινγκς"}, {"Σαν Αντόνιο Σπερς", "Σπερς"},
            {"Τορόντο Ράπτορς", "Ράπτορς"}, {"Γιούτα Τζαζ", "Τζαζ"}, {"Ουάσιγκτον Ουίζαρντς", "Ουίζαρντς"}};
        for (String[] p : pairs) SHORT.put(p[0], p[1]);
    }

    /**
     * The shorter form a card falls back to when a club's card name doesn't fit even at the style's smallest size
     * (CardModel.fitName): the name fans use when space is tight. Keyed by the card name in either language.
     */
    static String tightName(String cardName) { return cardName == null ? null : TIGHT.get(cardName); }

    /**
     * A club's abbreviation, used only where its card name can't fit even by running on (CardModel.fitName step 4).
     * Panathinaikos also has PAO / ΠΑΟ as its short form (TIGHT), so it takes PAO before running on at a small size.
     */
    static String abbreviation(String cardName) {
        if (cardName == null) return null;
        switch (cardName) {
            case "Panathinaikos": return "PAO";
            case "Παναθηναϊκός": return "ΠΑΟ";
            default: return null;
        }
    }

    private static final Map<String, String> TIGHT = new HashMap<>();
    static {
        String[][] pairs = {
            {"Partizan Belgrade", "Partizan"}, {"Partizan Mozzart Bet", "Partizan"}, {"Crvena Zvezda", "Zvezda"},
            {"Crvena zvezda", "Zvezda"}, {"Crvena Zvezda Meridianbet", "Zvezda"}, {"Red Star Belgrade", "Red Star"},
            {"Ερυθρός Αστέρας", "Ερυθρός"}, {"Maccabi Tel Aviv", "Maccabi"}, {"Maccabi Tel-Aviv", "Maccabi"},
            {"Maccabi Playtika Tel Aviv", "Maccabi"}, {"Hapoel Tel Aviv", "Hapoel TA"}, {"Hapoel TLV", "Hapoel TA"},
            {"Χάποελ Τελ Αβίβ", "Χάποελ ΤΑ"}, {"Hapoel Jerusalem", "Hapoel JLM"}, {"Newcastle United", "Newcastle"},
            {"Tottenham Hotspur", "Spurs"}, {"Tottenham", "Spurs"}, {"Borussia Dortmund", "Dortmund"},
            {"Asteras Tripoli", "Asteras"}, {"Asteras Aktor", "Asteras"}, {"Αστέρας Τρ.", "Αστέρας"},
            {"Αστέρας Τρίπολης", "Αστέρας"}, {"Μπορούσια Ντόρτμουντ", "Ντόρτμουντ"}, {"Eintracht Frankfurt", "Frankfurt"},
            {"Άιντραχτ Φρανκφούρτης", "Άιντραχτ"}, {"Φενέρμπαχτσε", "Φενέρ"}, {"Fenerbahce Beko", "Fenerbahce"},
            {"Γαλατασαράι", "Γαλατά"},
            // Panathinaikos (football and basketball share the card name): PAO, as its fans and its neighbours' sizes have it
            {"Panathinaikos", "PAO"}, {"Παναθηναϊκός", "ΠΑΟ"},
            {"Μπότεβγκραντ", "Μπάλκαν"}};
        for (String[] p : pairs) TIGHT.put(p[0], p[1]);
    }

    // ---------- dates ----------
    static long startOfDay(Calendar c) {
        Calendar d = (Calendar) c.clone();
        d.set(Calendar.HOUR_OF_DAY, 0); d.set(Calendar.MINUTE, 0); d.set(Calendar.SECOND, 0); d.set(Calendar.MILLISECOND, 0);
        return d.getTimeInMillis();
    }

    static String day(long t) {
        Calendar now = Calendar.getInstance(), c = Calendar.getInstance();
        c.setTimeInMillis(t);
        int days = (int) Math.round((startOfDay(c) - startOfDay(now)) / 86400000.0);
        return days == 0 ? t("today") : days == 1 ? t("tomorrow") : days == -1 ? t("yesterday")
            : new SimpleDateFormat(el() ? "EEE d/M" : us ? "EEE, MMM d" : "EEE d MMM", el() || !us ? locale() : Locale.US).format(c.getTime());
    }

    /** A viewer in the US or Canada, in English: "Sat, Nov 21" and "9:15 PM" (UK forms everywhere else). */
    private static volatile boolean us = false;

    static void region(String country) {
        us = "US".equals(country) || "CA".equals(country);
        greekViewer = country == null || "GR".equals(country) || "CY".equals(country);
    }

    /** A viewer in Greece or Cyprus: everything reads exactly as in Fanela 1.0. */
    private static volatile boolean greekViewer = true;

    private static volatile boolean h24 = true;

    /**
     * The clock: Greek is always 24-hour ("21:15", never "9:15 μ.μ."), whatever the TV's setting; English follows the
     * TV's 12/24-hour setting (read with the language).
     */
    static boolean clock24() { return h24 || el(); }

    /** Tests: the TV's 12/24-hour setting. */
    static void clock24(boolean on) { h24 = on; }

    /** "Saturday 8 November" / "Σάββατο 8 Νοεμβρίου" (today / tomorrow / yesterday when close). */
    static String longDate(long t) {
        String d = day(t);
        if (d.equals(t("today")) || d.equals(t("tomorrow")) || d.equals(t("yesterday"))) return d;
        return new SimpleDateFormat(el() ? "EEEE d MMMM" : us ? "EEEE, MMMM d" : "EEEE d MMMM", el() || !us ? locale() : Locale.US)
            .format(new java.util.Date(t));
    }

    /** "Thu 12 Nov" / "Πεμ 12/11": the date alone, never "today" or "tomorrow" (it goes with a soon-word). */
    static String weekdayDate(long t) {
        return new SimpleDateFormat(el() ? "EEE d/M" : us ? "EEE, MMM d" : "EEE d MMM", el() || !us ? locale() : Locale.US)
            .format(new java.util.Date(t));
    }

    static String time(long t) {
        boolean h = clock24();
        return new SimpleDateFormat(h ? "HH:mm" : "h:mm a", h || us ? Locale.US : locale()).format(new java.util.Date(t));
    }

    // ---------- Formula 1 and UFC: Settings words and credits (stream G; SPEC-F1-UFC §10) ----------
    // People stay in Latin script in both languages (SPEC-F1-UFC §4.3); "Formula 1" and "UFC" are written as they are.
    static {
        p("clubs_sports", "Οι ομάδες και τα αθλήματά σου", "Your clubs and sports");
        p("sports_group", "Άλλα αθλήματα", "More sports");
        p("sport_f1", "Formula 1", "Formula 1"); p("sport_ufc", "UFC", "UFC");
        p("f1_hint", "Ακολούθησε τη Formula 1 για μια σειρά με τα Γκραν Πρι. Ο οδηγός ή η ομάδα σου είναι προαιρετικά: αλλάζουν μόνο τι αναδεικνύει η κάρτα.",
            "Follow Formula 1 for a row of race weekends. A driver or a team is optional: it only changes what the card highlights.");
        p("ufc_hint", "Ακολούθησε το UFC για μια σειρά με τις διοργανώσεις του. Οι μαχητές είναι προαιρετικοί: όποτε αγωνίζονται, η κάρτα δείχνει τον δικό τους αγώνα.",
            "Follow UFC for a row of events. Fighters are optional: their bouts become the card's headline, on any event.");
        p("f1_following", "Ακολουθείς · κάθε Γκραν Πρι", "Following · every race weekend");
        p("ufc_following", "Ακολουθείς", "Following");
        p("sport_not_followed", "Δεν ακολουθείς", "Not followed");
        p("f1_focus_label", "Οδηγοί · η επιλογή σου (προαιρετικά, έως 2)", "Drivers · your focus (optional, up to 2)");
        p("focus_max", "Έως δύο. Βγάλε πρώτα μία επιλογή.", "Two at most. Remove one first.");
        p("f1_failed", "Δεν φορτώθηκαν οι οδηγοί και οι ομάδες. Έλεγξε τη σύνδεση και άνοιξε ξανά τη Formula 1.",
            "The drivers and teams didn't load. Check the connection and open Formula 1 again.");
        p("ufc_events", "Διοργανώσεις", "Events");
        // two set lines (no orphan "UFC 335 …" alone on the second): OptionRow breaks at the \n
        p("ufc_events_hint", "Όλες: τα αριθμημένα UFC και τα Fight Night.\nΜόνο αριθμημένες: UFC 334, UFC 335 …",
            "All: numbered events and Fight Nights.\nNumbered only: UFC 334, UFC 335 …");
        p("scope_all", "Όλες", "All"); p("scope_numbered", "Μόνο αριθμημένες", "Numbered only");
        p("ufc_fighters_label", "Μαχητές · προαιρετικά · από τις επόμενες κάρτες", "Fighters · optional · from the next cards");
        p("ufc_fighters_follow_first", "Ακολούθησε το UFC για να διαλέξεις μαχητές από τις επόμενες κάρτες.",
            "Follow UFC to choose fighters from the next cards.");
        p("ufc_fighters_none", "Οι μαχητές εμφανίζονται εδώ μόλις ανακοινωθούν οι επόμενες κάρτες.",
            "The fighters show here once the next cards are announced.");
        p("card_style_hint_event", "Πώς σχεδιάζει το Fanela τις κάρτες σου στην αρχική οθόνη της τηλεόρασης και στην εφαρμογή. Οι προεπισκοπήσεις δείχνουν την επόμενη διοργάνωση που ακολουθείς.",
            "How Fanela draws your cards on the TV's home screen and in the app. The previews show the next event you follow.");
        p("credits_sports", "Formula 1 και UFC: πρόγραμμα, αποτελέσματα, κατατάξεις και μαχητές από το ESPN. Περιγράμματα πιστών: bacinger/f1-circuits στο GitHub (MIT License).",
            "Formula 1 and UFC: schedules, results, standings and fighters from ESPN. Circuit outlines: bacinger/f1-circuits on GitHub (MIT License).");
    }
}
