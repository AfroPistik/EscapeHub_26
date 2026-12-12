package com.team.mission.navigation;

import com.team.IntegrationTestBase;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.fixture.VillaDiodatiFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FinalStageControllerIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "villa-diodati";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // Ο πραγματικός ορισμός του Villa Diodati δεν υπάρχει ακόμα: δίνουμε το fixture.
    @MockitoBean
    private MissionDefinitionProvider definitionProvider;

    @BeforeEach
    void stubDefinition() {
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.of(VillaDiodatiFixture.definition()));
    }

    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    private MockHttpSession loginAs(String name) throws Exception {
        registerUser(name + "@example.com", name, "password123");
        return login(name + "@example.com", "password123");
    }

    private long createTeamId(MockHttpSession session, String teamName) throws Exception {
        Number id = field(createTeam(session, teamName), "$.id");
        return id.longValue();
    }

    private void addMember(long teamId, String username) {
        jdbcTemplate.update(
                "insert into team_members (team_id, user_id, role) "
                        + "values (?, (select id from users where username = ?), 'MEMBER')",
                teamId, username);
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

    private void setState(long sessionId, String revealed, String unlocked, String solved) {
        jdbcTemplate.update("update mission_sessions set "
                + "revealed_evidence_ids = " + revealed + ", "
                + "unlocked_stage_ids = " + unlocked + ", "
                + "solved_puzzle_ids = " + solved + " where id = ?", sessionId);
    }

    private static final String ROUTES_UNLOCKED =
            "ARRAY['stage-letter','stage-portrait','stage-book']";

    @Test
    void finalStage_atStart_isLockedWithAllEvidenceMissing() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long sessionId = startSession(alice, createTeamId(alice, "Alpha Team"));
        setState(sessionId, "ARRAY['ev-intro']", ROUTES_UNLOCKED, "ARRAY[]::text[]");

        mvc.perform(get("/api/sessions/" + sessionId + "/final-stage").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stageId").value("stage-final"))
                .andExpect(jsonPath("$[0].unlocked").value(false))
                .andExpect(jsonPath("$[0].requiredCount").value(3))
                .andExpect(jsonPath("$[0].missingCount").value(3));
    }

    @Test
    void finalStage_withTwoRoutesSolved_reportsOneMissingAndLeaksNoContent() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long sessionId = startSession(alice, createTeamId(alice, "Alpha Team"));
        setState(sessionId, "ARRAY['ev-intro','ev-letter','ev-portrait']", ROUTES_UNLOCKED,
                "ARRAY['p-letter','p-portrait']");

        mvc.perform(get("/api/sessions/" + sessionId + "/final-stage").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].unlocked").value(false))
                .andExpect(jsonPath("$[0].missingCount").value(1))
                .andExpect(jsonPath("$[0].message", not(containsString("ev-"))))
                .andExpect(jsonPath("$[0].message", not(containsString("FRANKENSTEIN"))));
    }

    @Test
    void finalStage_withAllRoutesSolved_isUnlocked() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long sessionId = startSession(alice, createTeamId(alice, "Alpha Team"));
        setState(sessionId, "ARRAY['ev-intro','ev-letter','ev-portrait','ev-book']",
                "ARRAY['stage-letter','stage-portrait','stage-book','stage-final']",
                "ARRAY['p-letter','p-portrait','p-book']");

        mvc.perform(get("/api/sessions/" + sessionId + "/final-stage").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].unlocked").value(true))
                .andExpect(jsonPath("$[0].missingCount").value(0));
    }

    @Test
    void finalStage_asTeamMember_returns200() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession bob = loginAs("bob");
        long teamId = createTeamId(alice, "Alpha Team");
        addMember(teamId, "bob");
        long sessionId = startSession(alice, teamId);
        setState(sessionId, "ARRAY['ev-intro']", ROUTES_UNLOCKED, "ARRAY[]::text[]");

        mvc.perform(get("/api/sessions/" + sessionId + "/final-stage").session(bob))
                .andExpect(status().isOk());
    }

    @Test
    void finalStage_asUserOfAnotherTeam_returns403NotAMember() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession carol = loginAs("carol");
        long sessionId = startSession(alice, createTeamId(alice, "Alpha Team"));
        createTeamId(carol, "Other Team");

        mvc.perform(get("/api/sessions/" + sessionId + "/final-stage").session(carol))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
    }

    @Test
    void finalStage_unknownSession_returns404() throws Exception {
        MockHttpSession alice = loginAs("alice");

        mvc.perform(get("/api/sessions/999999/final-stage").session(alice))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void finalStage_withoutLogin_returns401() throws Exception {
        mvc.perform(get("/api/sessions/1/final-stage"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}