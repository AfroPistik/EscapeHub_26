package com.team.mission.fixture;

import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.MissionEngine;
import com.team.mission.api.MissionState;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RequiresAll;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Stage;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Αποστολή δοκιμής με 3 ανεξάρτητες διαδρομές και τελικό στάδιο.
 * ΜΟΝΟ για tests: οι λύσεις και τα κείμενα δεν είναι τα πραγματικά του σεναρίου.
 */
public final class VillaDiodatiFixture {

    public static final String STAGE_LETTER = "stage-letter";
    public static final String STAGE_PORTRAIT = "stage-portrait";
    public static final String STAGE_BOOK = "stage-book";
    public static final String STAGE_FINAL = "stage-final";

    public static final String P_LETTER = "p-letter";
    public static final String P_PORTRAIT = "p-portrait";
    public static final String P_BOOK = "p-book";

    public static final String EV_INTRO = "ev-intro";
    public static final String EV_LETTER = "ev-letter";
    public static final String EV_PORTRAIT = "ev-portrait";
    public static final String EV_BOOK = "ev-book";

    public static final List<String> ROUTE_PUZZLES = List.of(P_LETTER, P_PORTRAIT, P_BOOK);

    private static final Map<String, String> SOLUTIONS = Map.of(
            P_LETTER, "GENEVA",
            P_PORTRAIT, "POLIDORI",
            P_BOOK, "FRANKENSTEIN");

    private VillaDiodatiFixture() { }

    public static String solutionOf(String puzzleId) {
        return SOLUTIONS.get(puzzleId);
    }

    public static MissionDefinition definition() {
        var intro = new Evidence(EV_INTRO, "Σημείωμα αποστολής", true, "LOCAL_TEXT", null, "Καλώς ήρθατε");
        var letter = new Evidence(EV_LETTER, "Επιστολή", false, "LOCAL_TEXT", null, "Κείμενο επιστολής");
        var portrait = new Evidence(EV_PORTRAIT, "Πορτρέτο", false, "LOCAL_TEXT", null, "Κείμενο πορτρέτου");
        var book = new Evidence(EV_BOOK, "Βιβλίο", false, "LOCAL_TEXT", null, "Κείμενο βιβλίου");

        var sLetter = new Stage(STAGE_LETTER, "Επιστολή", Set.of(), Set.of(P_LETTER));
        var sPortrait = new Stage(STAGE_PORTRAIT, "Πορτρέτο", Set.of(), Set.of(P_PORTRAIT));
        var sBook = new Stage(STAGE_BOOK, "Βιβλίο", Set.of(), Set.of(P_BOOK));
        var sFinal = new Stage(STAGE_FINAL, "Τελικό αρχείο", Set.of(), Set.of());

        var pLetter = new Puzzle(P_LETTER, "Η επιστολή", solutionOf(P_LETTER), "TEXT_ANSWER", Set.of());
        var pPortrait = new Puzzle(P_PORTRAIT, "Το πορτρέτο", solutionOf(P_PORTRAIT), "TEXT_ANSWER", Set.of());
        var pBook = new Puzzle(P_BOOK, "Το βιβλίο", solutionOf(P_BOOK), "TEXT_ANSWER", Set.of());

        return new MissionDefinition(
                "villa-diodati-fixture",
                "Villa Diodati (fixture)",
                "Fixture μόνο για tests",
                Set.of(intro, letter, portrait, book),
                Set.of(sLetter, sPortrait, sBook, sFinal),
                Set.of(pLetter, pPortrait, pBook),
                Set.of(new RevealWhen("r-reveal-letter", EV_LETTER, P_LETTER),
                        new RevealWhen("r-reveal-portrait", EV_PORTRAIT, P_PORTRAIT),
                        new RevealWhen("r-reveal-book", EV_BOOK, P_BOOK),
                        new RequiresAll("r-final", STAGE_FINAL, Set.of(EV_LETTER, EV_PORTRAIT, EV_BOOK))),
                Set.of(STAGE_LETTER, STAGE_PORTRAIT, STAGE_BOOK),
                Set.of(EV_INTRO));
    }

    /** Λύνει τον γρίφο με τη σωστή απάντηση και επιστρέφει τη νέα κατάσταση (αλλιώς αποτυγχάνει το test). */
    public static MissionState solve(MissionEngine engine, MissionDefinition definition,
                                     MissionState state, String puzzleId) {
        ApplyResult result = engine.apply(definition, state, new SubmitAnswer(puzzleId, solutionOf(puzzleId)));
        if (!(result instanceof Applied applied)) {
            throw new AssertionError("Expected Applied for " + puzzleId + " but was " + result);
        }
        return applied.newState();
    }
}