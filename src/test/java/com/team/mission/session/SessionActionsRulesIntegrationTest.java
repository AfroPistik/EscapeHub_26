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

import static com.team.mission.session.TestMissionDefinitionConfig.TEST_MISSION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ενέργειες παίκτη που φτάνουν στη μηχανή, με τον ορισμό test-mission:
 * δεκτή απάντηση, κλειδωμένο στάδιο, λάθος απάντηση, ξεκλείδωμα από συνδυασμό διαδρομών,
 * ολοκληρωμένη session. Οι sessions φτιάχνονται απευθείας (το test-mission δεν είναι στον κατάλογο).
 */
@Import(TestMissionDefinitionConfig.class)
class SessionActionsRulesIntegrationTest extends IntegrationTestBase {

    @Autowired
    private MissionSessionRepository missionSessionRepository;

    @Autowired
    private MissionEngine engine;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    /** Η alice φτιάχνει ομάδα και session του test-mission με την αρχική κατάσταση του ορισμού. */
    private long createTestSession(MockHttpSession[] aliceHolder) throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        MockHttpSession alice = login("alice@example.com", "password123");
        aliceHolder[0] = alice;
        Number teamId = field(createTeam(alice, "Alpha Team"), "$.id");
        Long aliceId = jdbcTemplate.queryForObject("select id from users where username = 'alice'", Long.class);

        MissionSession session = new MissionSession();
        session.setTeamId(teamId.longValue());
        session.setMissionId(TEST_MISSION);
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.setStartedBy(aliceId);
        session.updateProgress(engine.initialState(TestMissionDefinitionConfig.definition()));
        return missionSessionRepository.saveAndFlush(session).getId();
    }

    private String answer(String puzzleId, String value) {
        return "{\"puzzleId\": \"" + puzzleId + "\", \"answer\": \"" + value + "\"}";
    }

    private int solvedPuzzleCount(long sessionId) {
        Integer count = jdbcTemplate.queryForObject(
                "select cardinality(solved_puzzle_ids) from mission_sessions where id = ?", Integer.class, sessionId);
        return count == null ? 0 : count;
    }

    @Test
    void correctAnswer_returns200_andSavesProgress() throws Exception {
        MockHttpSession[] alice = new MockHttpSession[1];
        long sessionId = createTestSession(alice);

        mvc.perform(post("/api/sessions/" + sessionId + "/answers").session(alice[0])
                        .contentType(MediaType.APPLICATION_JSON).content(answer("p-open", "1816")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solvedPuzzleIds[0]").value("p-open"))
                .andExpect(jsonPath("$.revealedEvidenceIds[0]").value("ev-a"))
                .andExpect(jsonPath("$.progressPercent").value(50));

        assertEquals(1, solvedPuzzleCount(sessionId));
    }

    @Test
    void answerInLockedStage_returns403StageLocked_andProgressDoesNotChange() throws Exception {
        MockHttpSession[] alice = new MockHttpSession[1];
        long sessionId = createTestSession(alice);

        mvc.perform(post("/api/sessions/" + sessionId + "/answers").session(alice[0])
                        .contentType(MediaType.APPLICATION_JSON).content(answer("p-final", "frankenstein")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("STAGE_LOCKED"));

        assertEquals(0, solvedPuzzleCount(sessionId));
    }

    @Test
    void wrongAnswer_returns422IncorrectAnswer_andProgressDoesNotChange() throws Exception {
        MockHttpSession[] alice = new MockHttpSession[1];
        long sessionId = createTestSession(alice);

        mvc.perform(post("/api/sessions/" + sessionId + "/answers").session(alice[0])
                        .contentType(MediaType.APPLICATION_JSON).content(answer("p-open", "1999")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INCORRECT_ANSWER"));

        assertEquals(0, solvedPuzzleCount(sessionId));
    }

    @Test
    void finalStage_unlocksOnlyAfterEvidenceFromBothPaths() throws Exception {
        MockHttpSession[] alice = new MockHttpSession[1];
        long sessionId = createTestSession(alice);
        String url = "/api/sessions/" + sessionId;

        // Διαδρομή 1: λύση του p-open → αποκαλύπτει ev-a
        mvc.perform(post(url + "/answers").session(alice[0])
                        .contentType(MediaType.APPLICATION_JSON).content(answer("p-open", "1816")))
                .andExpect(status().isOk());
        // Μόνο με τη μία διαδρομή το τελικό στάδιο μένει κλειδωμένο
        mvc.perform(post(url + "/answers").session(alice[0])
                        .contentType(MediaType.APPLICATION_JSON).content(answer("p-final", "frankenstein")))
                .andExpect(status().isForbidden());
        // Διαδρομή 2: εξέταση του ev-b → ev-a + ev-b → ξεκλειδώνει το stage-final
        mvc.perform(post(url + "/inspect").session(alice[0])
                        .contentType(MediaType.APPLICATION_JSON).content("{\"itemId\": \"ev-b\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unlockedStageIds[0]").value("stage-final"));
        // Τώρα ο τελικός γρίφος λύνεται
        mvc.perform(post(url + "/answers").session(alice[0])
                        .contentType(MediaType.APPLICATION_JSON).content(answer("p-final", "frankenstein")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.progressPercent").value(100));
    }

    @Test
    void actionOnCompletedSession_returns409() throws Exception {
        MockHttpSession[] alice = new MockHttpSession[1];
        long sessionId = createTestSession(alice);
        jdbcTemplate.update("update mission_sessions set status = 'COMPLETED', completed_at = now() where id = ?",
                sessionId);

        mvc.perform(post("/api/sessions/" + sessionId + "/answers").session(alice[0])
                        .contentType(MediaType.APPLICATION_JSON).content(answer("p-open", "1816")))
                .andExpect(status().isConflict());

        assertEquals(0, solvedPuzzleCount(sessionId));
    }
}