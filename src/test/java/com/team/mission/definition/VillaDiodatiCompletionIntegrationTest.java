package com.team.mission.definition;

import com.jayway.jsonpath.JsonPath;
import com.team.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Η πραγματική αποστολή villa-diodati παίζεται μέχρι το τέλος μόνο μέσα από τα endpoints (E9).
 * Η αποστολή ολοκληρώνεται όταν λυθούν και οι γρίφοι του final-archive (χρειάζονται 2 παίκτες),
 * και η ολοκλήρωση αποθηκεύεται: status, πρόοδος 100%, χρόνος, 409 σε νέες ενέργειες
 * και 404 στην ενεργή session.
 */
class VillaDiodatiCompletionIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "villa-diodati";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockHttpSession alice;
    private MockHttpSession bob;
    private Number teamId;

    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    /** Η alice φτιάχνει ομάδα, ο bob μπαίνει σε αυτήν και ξεκινά η villa-diodati. */
    private String startSession() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        registerUser("bob@example.com", "bob", "password123");
        alice = login("alice@example.com", "password123");
        bob = login("bob@example.com", "password123");
        String team = createTeam(alice, "Alpha Team");
        teamId = field(team, "$.id");
        joinTeam(bob, field(team, "$.inviteCode"));
        String response = mvc.perform(post("/api/missions/" + MISSION + "/start").session(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\": " + teamId + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number sessionId = field(response, "$.id");
        return "/api/sessions/" + sessionId;
    }

    private ResultActions answer(MockHttpSession who, String url, String puzzleId, String value) throws Exception {
        return mvc.perform(post(url + "/answers").session(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"puzzleId\": \"" + puzzleId + "\", \"answer\": \"" + value + "\"}"));
    }

    /** Λύνει τους γρίφους των τριών διαδρομών, ώστε να ξεκλειδώσει το final-archive. */
    private void solveRoutes(String url) throws Exception {
        answer(alice, url, "villa-diodati-lookup-1816", "Cologny 1816").andExpect(status().isOk());
        answer(alice, url, "book-prometheus", "Mary Shelley 1818").andExpect(status().isOk());
        answer(alice, url, "portrait-identify", "Mary Shelley").andExpect(status().isOk());
        answer(alice, url, "portrait-spouse", "Percy Bysshe Shelley").andExpect(status().isOk());
    }

    @Test
    void solvingEveryPuzzleCompletesTheSessionAndClosesItForNewActions() throws Exception {
        String url = startSession();

        // Πριν από την ολοκλήρωση η ομάδα έχει ενεργή session.
        mvc.perform(get("/api/teams/" + teamId + "/sessions/active").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        solveRoutes(url);
        for (String step : new String[] {"CANDLESTICK", "DIARY", "MUSIC_BOX", "HIDDEN_DRAWER"}) {
            answer(alice, url, "puzzle-seq-library-objects", step).andExpect(status().isOk());
        }
        answer(alice, url, "puzzle-collab-cipher-lock", "PART_A:1816").andExpect(status().isOk());
        answer(bob, url, "puzzle-collab-cipher-lock", "PART_B:MS")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.progressPercent").value(100));

        // Η ολοκλήρωση έχει αποθηκευτεί: το GET δείχνει status, πρόοδο και χρόνο.
        String body = mvc.perform(get(url).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.progressPercent").value(100))
                .andExpect(jsonPath("$.completedAt").isNotEmpty())
                .andExpect(jsonPath("$.durationSeconds").isNumber())
                .andReturn().getResponse().getContentAsString();
        Instant startedAt = Instant.parse(JsonPath.read(body, "$.startedAt"));
        Instant completedAt = Instant.parse(JsonPath.read(body, "$.completedAt"));
        assertTrue(completedAt.isAfter(startedAt), "completedAt must be after startedAt");

        // Νέα ενέργεια σε ολοκληρωμένη session: 409.
        answer(alice, url, "portrait-spouse", "Percy Bysshe Shelley").andExpect(status().isConflict());
        mvc.perform(post(url + "/inspect").session(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"itemId\": \"book\"}"))
                .andExpect(status().isConflict());

        // Η ολοκληρωμένη session δεν είναι πια ενεργή.
        mvc.perform(get("/api/teams/" + teamId + "/sessions/active").session(alice))
                .andExpect(status().isNotFound());
    }

    @Test
    void sessionStaysActiveWhileTheFinalArchivePuzzlesAreUnsolved() throws Exception {
        String url = startSession();

        solveRoutes(url);

        mvc.perform(get(url).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.completedAt").doesNotExist());
    }
}