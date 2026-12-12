package com.team.mission.session;

import com.team.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ενέργειες παίκτη που απορρίπτονται πριν φτάσουν στη μηχανή (δεν χρειάζονται ορισμό αποστολής):
 * χωρίς login, μη έγκυρο σώμα, μη μέλος, ανύπαρκτη session.
 */
class SessionActionsIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "villa-diodati";
    private static final String ANSWER = "{\"puzzleId\": \"p-letter\", \"answer\": \"1816\"}";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // Καθαρίζουμε τη βάση και ΜΕΤΑ από κάθε test (το CASCADE σβήνει και τα mission_sessions).
    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    private MockHttpSession loginAs(String name) throws Exception {
        registerUser(name + "@example.com", name, "password123");
        return login(name + "@example.com", "password123");
    }

    private long startSession(MockHttpSession owner, String teamName) throws Exception {
        Number teamId = field(createTeam(owner, teamName), "$.id");
        String body = mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\": " + teamId.longValue() + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = field(body, "$.id");
        return id.longValue();
    }

    private int solvedPuzzleCount(long sessionId) {
        Integer count = jdbcTemplate.queryForObject(
                "select cardinality(solved_puzzle_ids) from mission_sessions where id = ?", Integer.class, sessionId);
        return count == null ? 0 : count;
    }

    @Test
    void answer_withoutLogin_returns401() throws Exception {
        mvc.perform(post("/api/sessions/1/answers")
                        .contentType(MediaType.APPLICATION_JSON).content(ANSWER))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void answer_withBlankFields_returns400() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long sessionId = startSession(alice, "Alpha Team");

        mvc.perform(post("/api/sessions/" + sessionId + "/answers")
                        .session(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"puzzleId\": \"\", \"answer\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void combine_withEmptyEvidenceList_returns400() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long sessionId = startSession(alice, "Alpha Team");

        mvc.perform(post("/api/sessions/" + sessionId + "/combine")
                        .session(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"evidenceIds\": []}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void answer_byUserOfAnotherTeam_returns403_andProgressDoesNotChange() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession carol = loginAs("carol");
        long sessionId = startSession(alice, "Alpha Team");
        createTeam(carol, "Other Team");

        mvc.perform(post("/api/sessions/" + sessionId + "/answers")
                        .session(carol)
                        .contentType(MediaType.APPLICATION_JSON).content(ANSWER))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));

        assertEquals(0, solvedPuzzleCount(sessionId));
    }

    @Test
    void inspect_unknownSession_returns404() throws Exception {
        MockHttpSession alice = loginAs("alice");

        mvc.perform(post("/api/sessions/999999/inspect")
                        .session(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\": \"item-desk\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}