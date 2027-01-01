package com.team.mission.content;

import com.team.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import static org.hamcrest.Matchers.hasItem;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Δύο παίκτες ολοκληρώνουν τη Villa Diodati μόνο μέσω HTTP, χωρίς αλλαγές στη βάση. */
class VillaDiodatiCompletionIntegrationTest extends IntegrationTestBase {

    private MockHttpSession alice;
    private MockHttpSession bob;
    private String url;

    private void startSession() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        registerUser("bob@example.com", "bob", "password123");
        alice = login("alice@example.com", "password123");
        bob = login("bob@example.com", "password123");
        String team = createTeam(alice, "Alpha Team");
        Number teamId = field(team, "$.id");
        joinTeam(bob, field(team, "$.inviteCode"));
        String response = mvc.perform(post("/api/missions/villa-diodati/start").session(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\": " + teamId + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number sessionId = field(response, "$.id");
        url = "/api/sessions/" + sessionId;
    }

    private ResultActions answer(MockHttpSession who, String puzzleId, String value) throws Exception {
        return mvc.perform(post(url + "/answers").session(who)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"puzzleId\": \"" + puzzleId + "\", \"answer\": \"" + value + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void twoPlayersCompleteTheMission() throws Exception {
        startSession();

        answer(alice, "villa-diodati-lookup-1816", "Cologny 1816");
        answer(alice, "book-prometheus", "Mary Shelley 1818");
        answer(alice, "portrait-identify", "Mary Shelley");
        answer(alice, "portrait-spouse", "Percy Bysshe Shelley")
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        for (String step : new String[] {"CANDLESTICK", "DIARY", "MUSIC_BOX", "HIDDEN_DRAWER"}) {
            answer(alice, "puzzle-seq-library-objects", step);
        }
        answer(alice, "puzzle-collab-cipher-lock", "PART_A:1816");
        answer(bob, "puzzle-collab-cipher-lock", "PART_B:MS")
                .andExpect(jsonPath("$.revealedEvidenceIds", hasItem("evidence-crypt")))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.progressPercent").value(100))
                .andExpect(jsonPath("$.completedAt").isNotEmpty());
    }
}