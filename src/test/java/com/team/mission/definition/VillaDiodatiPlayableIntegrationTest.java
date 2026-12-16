package com.team.mission.definition;

import com.team.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Η πραγματική αποστολή villa-diodati (missions/villa-diodati.json, λύσεις από τα snapshots)
 * παίζεται μέσα από τα endpoints: έναρξη, γρίφοι των τριών διαδρομών σε δύο διαφορετικές σειρές,
 * και ξεκλείδωμα του final-archive μόνο όταν έχουν βρεθεί και τα τρία ευρήματα.
 */
class VillaDiodatiPlayableIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "villa-diodati";
    private static final String FINAL_STAGE = "final-archive";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockHttpSession alice;

    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    /** Η alice φτιάχνει ομάδα και ξεκινά τη villa-diodati από το πραγματικό endpoint. */
    private String startSession() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        alice = login("alice@example.com", "password123");
        Number teamId = field(createTeam(alice, "Alpha Team"), "$.id");
        String response = mvc.perform(post("/api/missions/" + MISSION + "/start").session(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\": " + teamId + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number sessionId = field(response, "$.id");
        return "/api/sessions/" + sessionId;
    }

    private ResultActions answer(String url, String puzzleId, String value) throws Exception {
        return mvc.perform(post(url + "/answers").session(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"puzzleId\": \"" + puzzleId + "\", \"answer\": \"" + value + "\"}"));
    }

    @Test
    void letterBookPortrait_unlocksTheFinalArchiveOnlyAtTheEnd() throws Exception {
        String url = startSession();

        answer(url, "villa-diodati-lookup-1816", "Percy Bysshe Shelley")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revealedEvidenceIds", hasItem("geneva-1816")))
                .andExpect(jsonPath("$.unlockedStageIds", not(hasItem(FINAL_STAGE))));
        answer(url, "book-prometheus", "Mary Shelley 1818")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revealedEvidenceIds", hasItem("book")))
                .andExpect(jsonPath("$.unlockedStageIds", not(hasItem(FINAL_STAGE))));
        answer(url, "portrait-identify", "Mary Shelley")
                .andExpect(status().isOk());
        answer(url, "portrait-spouse", "Percy Bysshe Shelley")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revealedEvidenceIds", hasItem("person")))
                .andExpect(jsonPath("$.unlockedStageIds", hasItem(FINAL_STAGE)))
                .andExpect(jsonPath("$.progressPercent").value(100));
    }

    @Test
    void portraitLetterBook_alsoUnlocksTheFinalArchive() throws Exception {
        String url = startSession();

        answer(url, "portrait-identify", "Mary Shelley")
                .andExpect(status().isOk());
        answer(url, "portrait-spouse", "percy bysshe shelley")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unlockedStageIds", not(hasItem(FINAL_STAGE))));
        answer(url, "villa-diodati-lookup-1816", "Percy Bysshe Shelley")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unlockedStageIds", not(hasItem(FINAL_STAGE))));
        answer(url, "book-prometheus", "Mary Shelley 1818")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unlockedStageIds", hasItem(FINAL_STAGE)))
                .andExpect(jsonPath("$.progressPercent").value(100));
    }

    @Test
    void parentNameIsRejectedAsTheSpouse() throws Exception {
        String url = startSession();
        answer(url, "portrait-identify", "Mary Shelley")
                .andExpect(status().isOk());

        answer(url, "portrait-spouse", "William Godwin")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INCORRECT_ANSWER"));
    }
}