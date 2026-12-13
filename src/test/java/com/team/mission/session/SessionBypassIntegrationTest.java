package com.team.mission.session;

import com.team.IntegrationTestBase;
import com.team.mission.api.MissionEngine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import static com.team.mission.session.TestMissionDefinitionConfig.TEST_MISSION;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Σενάρια παράκαμψης κανόνων: requests που στέλνονται απευθείας στο API (όχι από το frontend)
 * και παραβιάζουν τους κανόνες της αποστολής. Σε κάθε απόρριψη η κατάσταση στη βάση δεν αλλάζει.
 * Χρησιμοποιεί τον ορισμό test-mission (TestMissionDefinitionConfig) του #217.
 */
@Import(TestMissionDefinitionConfig.class)
class SessionBypassIntegrationTest extends IntegrationTestBase {

    @Autowired
    private MissionSessionRepository missionSessionRepository;

    @Autowired
    private MissionEngine engine;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockHttpSession alice;
    private MockHttpSession bob;

    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    /** Η alice (OWNER) και ο bob (MEMBER) είναι στην ίδια ομάδα, με session του test-mission. */
    private long createTestSession() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        registerUser("bob@example.com", "bob", "password123");
        alice = login("alice@example.com", "password123");
        bob = login("bob@example.com", "password123");

        Number teamId = field(createTeam(alice, "Alpha Team"), "$.id");
        jdbcTemplate.update("insert into team_members (team_id, user_id, role) "
                + "values (?, (select id from users where username = 'bob'), 'MEMBER')", teamId.longValue());
        Long aliceId = jdbcTemplate.queryForObject("select id from users where username = 'alice'", Long.class);

        MissionSession session = new MissionSession();
        session.setTeamId(teamId.longValue());
        session.setMissionId(TEST_MISSION);
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.setStartedBy(aliceId);
        session.updateProgress(engine.initialState(TestMissionDefinitionConfig.definition()));
        return missionSessionRepository.saveAndFlush(session).getId();
    }

    private ResultActions act(MockHttpSession who, long sessionId, String action, String body) throws Exception {
        return mvc.perform(post("/api/sessions/" + sessionId + "/" + action)
                .session(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String answer(String puzzleId, String value) {
        return "{\"puzzleId\": \"" + puzzleId + "\", \"answer\": \"" + value + "\"}";
    }

    private String inspect(String itemId) {
        return "{\"itemId\": \"" + itemId + "\"}";
    }

    /** Πόσα στοιχεία έχει η στήλη-λίστα της session στη βάση (το column είναι πάντα σταθερά του test). */
    private int count(long sessionId, String column) {
        Integer count = jdbcTemplate.queryForObject(
                "select cardinality(" + column + ") from mission_sessions where id = ?", Integer.class, sessionId);
        return count == null ? 0 : count;
    }

    @Test
    void solvedPuzzle_cannotBeSolvedAgain_returns409() throws Exception {
        long id = createTestSession();
        act(alice, id, "answers", answer("p-open", "1816")).andExpect(status().isOk());

        act(alice, id, "answers", answer("p-open", "1816"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PUZZLE_ALREADY_SOLVED"));

        assertEquals(1, count(id, "solved_puzzle_ids"));
    }

    @Test
    void unknownPuzzle_returns404_andNothingChanges() throws Exception {
        long id = createTestSession();

        act(alice, id, "answers", answer("p-fake", "x"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PUZZLE_NOT_FOUND"));

        assertEquals(0, count(id, "solved_puzzle_ids"));
    }

    @Test
    void inspectLockedEvidence_returns403_andNothingIsRevealed() throws Exception {
        long id = createTestSession();

        // Το ev-a αποκαλύπτεται μόνο όταν λυθεί το p-open.
        act(alice, id, "inspect", inspect("ev-a"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EVIDENCE_LOCKED"));

        assertEquals(0, count(id, "revealed_evidence_ids"));
    }

    @Test
    void inspectUnknownItem_returns404() throws Exception {
        long id = createTestSession();

        act(alice, id, "inspect", inspect("item-fake"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("EVIDENCE_NOT_FOUND"));

        assertEquals(0, count(id, "revealed_evidence_ids"));
    }

    @Test
    void inspectSameEvidenceTwice_returns409() throws Exception {
        long id = createTestSession();
        act(alice, id, "inspect", inspect("ev-b")).andExpect(status().isOk());

        act(alice, id, "inspect", inspect("ev-b"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_REVEALED"));

        assertEquals(1, count(id, "revealed_evidence_ids"));
    }

    @Test
    void combineEvidenceThatIsNotRevealed_returns403_andFinalStageStaysLocked() throws Exception {
        long id = createTestSession();

        act(alice, id, "combine", "{\"evidenceIds\": [\"ev-a\", \"ev-b\"]}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(
                        anyOf(is("EVIDENCE_NOT_REVEALED"), is("INSUFFICIENT_EVIDENCE"))));

        // Ξεκλειδωμένο παραμένει μόνο το αρχικό στάδιο (stage-start).
        assertEquals(1, count(id, "unlocked_stage_ids"));
    }

    @Test
    void regularMember_canPlay() throws Exception {
        long id = createTestSession();

        act(bob, id, "answers", answer("p-open", "1816"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solvedPuzzleIds[0]").value("p-open"));
    }
}
