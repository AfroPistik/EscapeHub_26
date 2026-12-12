package com.team.mission.villadiodati;

import com.team.IntegrationTestBase;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.MissionEngine;
import com.team.mission.api.MissionState;
import com.team.mission.api.SessionStateReader;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.finalarchive.FinalArchive;
import com.team.mission.finalarchive.FinalArchiveRepository;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static com.team.mission.villadiodati.VillaDiodatiFinalStage.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Παίζει το Villa Diodati ως το τέλος: ομάδα, έναρξη, τρεις διαδρομές με τη σωστή μηχανή,
 * τελικό αρχείο και μήνυμα νίκης, όλα μέσω των πραγματικών endpoints.
 *
 * Προς το παρόν η υποβολή απάντησης γίνεται απευθείας στη μηχανή και η κατάσταση αποθηκεύεται στη βάση,
 * γιατί δεν υπάρχει ακόμα endpoint υποβολής απάντησης. Η ολοκλήρωση γίνεται με update (E9).
 */
class VillaDiodatiEndToEndTest extends IntegrationTestBase {

    private static final String MISSION = "villa-diodati";
    private static final String STAGE_LETTER = "stage-letter";
    private static final String STAGE_PORTRAIT = "stage-portrait";
    private static final String STAGE_BOOK = "stage-book";

    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MissionEngine engine;
    @Autowired private SessionStateReader stateReader;
    @Autowired private FinalArchiveRepository archives;

    // Ο πραγματικός ορισμός δεν υπάρχει ακόμα: ο provider δίνει τον ορισμό του τεστ.
    @MockitoBean
    private MissionDefinitionProvider definitionProvider;

    private final MissionDefinition definition = definition();

    @BeforeEach
    void stubDefinition() {
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.of(definition));
    }

    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    /** Τρεις ανεξάρτητες διαδρομές και το πραγματικό τελικό στάδιο με τον κανόνα RequiresAll. */
    private static MissionDefinition definition() {
        var intro = new Evidence("ev-intro", "Σημείωμα αποστολής", true, "LOCAL_TEXT", null, "Καλώς ήρθατε");
        var geneva = new Evidence(EV_GENEVA_1816, "Επιστολή", false, "LOCAL_TEXT", null, "Κείμενο επιστολής");
        var person = new Evidence(EV_PERSON, "Πορτρέτο", false, "LOCAL_TEXT", null, "Κείμενο πορτρέτου");
        var book = new Evidence(EV_BOOK, "Βιβλίο", false, "LOCAL_TEXT", null, "Κείμενο βιβλίου");

        var sLetter = new Stage(STAGE_LETTER, "Επιστολή", Set.of(), Set.of("p-letter"));
        var sPortrait = new Stage(STAGE_PORTRAIT, "Πορτρέτο", Set.of(), Set.of("p-portrait"));
        var sBook = new Stage(STAGE_BOOK, "Βιβλίο", Set.of(), Set.of("p-book"));

        var pLetter = new Puzzle("p-letter", "Η επιστολή", "GENEVA", "TEXT_ANSWER", Set.of());
        var pPortrait = new Puzzle("p-portrait", "Το πορτρέτο", "POLIDORI", "TEXT_ANSWER", Set.of());
        var pBook = new Puzzle("p-book", "Το βιβλίο", "FRANKENSTEIN", "TEXT_ANSWER", Set.of());

        return new MissionDefinition(
                MISSION, "Villa Diodati", "Αποστολή δοκιμής",
                Set.of(intro, geneva, person, book),
                Set.of(sLetter, sPortrait, sBook, VillaDiodatiFinalStage.stage()),
                Set.of(pLetter, pPortrait, pBook),
                Set.of(new RevealWhen("r-letter", EV_GENEVA_1816, "p-letter"),
                        new RevealWhen("r-portrait", EV_PERSON, "p-portrait"),
                        new RevealWhen("r-book", EV_BOOK, "p-book"),
                        VillaDiodatiFinalStage.rule()),
                Set.of(STAGE_LETTER, STAGE_PORTRAIT, STAGE_BOOK),
                Set.of("ev-intro"));
    }

    private MockHttpSession loginAs(String name) throws Exception {
        registerUser(name + "@example.com", name, "password123");
        return login(name + "@example.com", "password123");
    }

    private long createTeamId(MockHttpSession session, String teamName) throws Exception {
        Number id = field(createTeam(session, teamName), "$.id");
        return id.longValue();
    }

    private long startSession(MockHttpSession owner, long teamId) throws Exception {
        String body = mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\": " + teamId + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = field(body, "$.id");
        return id.longValue();
    }

    private static String array(Set<String> ids) {
        if (ids.isEmpty()) {
            return "ARRAY[]::text[]";
        }
        return ids.stream().sorted().map(id -> "'" + id + "'")
                .collect(Collectors.joining(",", "ARRAY[", "]::text[]"));
    }

    private void save(long sessionId, MissionState state) {
        jdbcTemplate.update("update mission_sessions set "
                + "revealed_evidence_ids = " + array(state.revealedEvidenceIds()) + ", "
                + "unlocked_stage_ids = " + array(state.unlockedStageIds()) + ", "
                + "solved_puzzle_ids = " + array(state.solvedPuzzleIds()) + " where id = ?", sessionId);
    }

    private void solve(long sessionId, String puzzleId, String answer) {
        MissionState current = stateReader.snapshotOf(sessionId).state();
        ApplyResult result = engine.apply(definition, current, new SubmitAnswer(puzzleId, answer));
        assertThat(result).as("answer to %s", puzzleId).isInstanceOf(Applied.class);
        save(sessionId, ((Applied) result).newState());
    }

    @Test
    void teamPlaysVillaDiodatiToTheEndAndSeesTheVictoryMessage() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long sessionId = startSession(alice, createTeamId(alice, "Alpha Team"));
        save(sessionId, engine.initialState(definition));
        String url = "/api/sessions/" + sessionId + "/final-archive";
        FinalArchive archive = archives.forMission(MISSION).orElseThrow();

        // 1. Καμία διαδρομή ακόμα: τελικό αρχείο κλειδωμένο, χωρίς κείμενο.
        mvc.perform(get(url).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unlocked").value(false))
                .andExpect(jsonPath("$.text").isEmpty())
                .andExpect(jsonPath("$.victoryMessage").isEmpty());

        // 2. Οι τρεις διαδρομές διαθέσιμες από την αρχή.
        mvc.perform(get("/api/sessions/" + sessionId + "/routes").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        // 3. Δύο διαδρομές σε τυχαία σειρά (βιβλίο, επιστολή): ακόμη κλειδωμένο.
        solve(sessionId, "p-book", "FRANKENSTEIN");
        solve(sessionId, "p-letter", "GENEVA");
        mvc.perform(get(url).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unlocked").value(false))
                .andExpect(jsonPath("$.text").isEmpty());

        // 4. Τρίτη διαδρομή: το τελικό αρχείο ξεκλειδώνει, ακόμη όχι μήνυμα νίκης.
        solve(sessionId, "p-portrait", "POLIDORI");
        mvc.perform(get(url).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unlocked").value(true))
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.title").value(archive.title()))
                .andExpect(jsonPath("$.text").value(archive.text()))
                .andExpect(jsonPath("$.victoryMessage").isEmpty());

        // 5. Ολοκλήρωση: εμφανίζεται το μήνυμα νίκης.
        jdbcTemplate.update("update mission_sessions set status = 'COMPLETED', "
                + "completed_at = started_at + interval '90 seconds' where id = ?", sessionId);
        mvc.perform(get(url).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true))
                .andExpect(jsonPath("$.victoryMessage").value(archive.victoryMessage()));
    }

    @Test
    void nonMemberCannotReadTheFinalArchive() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession carol = loginAs("carol");
        long sessionId = startSession(alice, createTeamId(alice, "Alpha Team"));
        createTeamId(carol, "Other Team");

        mvc.perform(get("/api/sessions/" + sessionId + "/final-archive").session(carol))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"))
                .andExpect(jsonPath("$.text").doesNotExist());
    }

    @Test
    void unknownSessionReturns404() throws Exception {
        MockHttpSession alice = loginAs("alice");

        mvc.perform(get("/api/sessions/999999/final-archive").session(alice))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void withoutLoginReturns401() throws Exception {
        mvc.perform(get("/api/sessions/1/final-archive"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}