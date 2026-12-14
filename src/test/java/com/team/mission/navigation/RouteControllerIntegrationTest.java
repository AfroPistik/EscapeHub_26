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
// Το @MockitoBean: βάλε το import με Alt+Enter (στο Spring Boot 4 / Spring 7 είναι στο
// org.springframework.test.context.bean.override.mockito)
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.hamcrest.Matchers.hasSize;
import java.util.Optional;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RouteControllerIntegrationTest extends IntegrationTestBase {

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

    /** Αρχική κατάσταση του fixture: οι τρεις διαδρομές ξεκλείδωτες. */
    private void setInitialState(long sessionId) {
        jdbcTemplate.update("update mission_sessions set "
                + "revealed_evidence_ids = ARRAY['ev-intro'], "
                + "unlocked_stage_ids = ARRAY['stage-letter','stage-portrait','stage-book'], "
                + "solved_puzzle_ids = ARRAY[]::text[] where id = ?", sessionId);
    }

    @Test
    void routes_asOwner_returnsThreeUnlockedRoutes() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long sessionId = startSession(alice, createTeamId(alice, "Alpha Team"));
        setInitialState(sessionId);

        mvc.perform(get("/api/sessions/" + sessionId + "/routes").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[*].stageId",
                        containsInAnyOrder("stage-letter", "stage-portrait", "stage-book")))
                .andExpect(jsonPath("$[?(@.unlocked == false)]").isEmpty())
                .andExpect(jsonPath("$[?(@.completed == true)]").isEmpty());
    }

    @Test
    void routes_asTeamMember_returns200() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession bob = loginAs("bob");
        long teamId = createTeamId(alice, "Alpha Team");
        addMember(teamId, "bob");
        long sessionId = startSession(alice, teamId);
        setInitialState(sessionId);

        mvc.perform(get("/api/sessions/" + sessionId + "/routes").session(bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void routes_afterSolvingOneRoute_marksOnlyThatRouteCompleted() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long sessionId = startSession(alice, createTeamId(alice, "Alpha Team"));
        setInitialState(sessionId);
        jdbcTemplate.update("update mission_sessions set solved_puzzle_ids = ARRAY['p-portrait'] where id = ?",
                sessionId);

        mvc.perform(get("/api/sessions/" + sessionId + "/routes").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.stageId == 'stage-portrait')].completed").value(true))
                .andExpect(jsonPath("$[?(@.completed == true)]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.unlocked == false)]").isEmpty());
    }

    @Test
    void routes_asUserOfAnotherTeam_returns403NotAMember() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession carol = loginAs("carol");
        long sessionId = startSession(alice, createTeamId(alice, "Alpha Team"));
        createTeamId(carol, "Other Team");

        mvc.perform(get("/api/sessions/" + sessionId + "/routes").session(carol))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"))
                .andExpect(jsonPath("$[0].stageId").doesNotExist());
    }

    @Test
    void routes_unknownSession_returns404() throws Exception {
        MockHttpSession alice = loginAs("alice");

        mvc.perform(get("/api/sessions/999999/routes").session(alice))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void routes_missionWithoutDefinition_returns404() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long sessionId = startSession(alice, createTeamId(alice, "Alpha Team"));
        when(definitionProvider.findById(anyString())).thenReturn(Optional.empty());

        mvc.perform(get("/api/sessions/" + sessionId + "/routes").session(alice))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void routes_withoutLogin_returns401() throws Exception {
        mvc.perform(get("/api/sessions/1/routes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}