package com.team.mission.session;

import com.team.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ActiveSessionIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "villa-diodati";

    @Autowired
    private JdbcTemplate jdbcTemplate;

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

    @Test
    void active_asOwner_returns200WithTheActiveSession() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long teamId = createTeamId(alice, "Alpha Team");
        long sessionId = startSession(alice, teamId);

        mvc.perform(get("/api/teams/" + teamId + "/sessions/active").session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(sessionId))
                .andExpect(jsonPath("$.teamId").value(teamId))
                .andExpect(jsonPath("$.missionId").value(MISSION))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void active_asMember_returns200() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession bob = loginAs("bob");
        long teamId = createTeamId(alice, "Alpha Team");
        addMember(teamId, "bob");
        long sessionId = startSession(alice, teamId);

        mvc.perform(get("/api/teams/" + teamId + "/sessions/active").session(bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(sessionId));
    }

    @Test
    void active_whenTeamHasNoSession_returns404() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long teamId = createTeamId(alice, "Alpha Team");

        mvc.perform(get("/api/teams/" + teamId + "/sessions/active").session(alice))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void active_whenOnlyCompletedSession_returns404() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long teamId = createTeamId(alice, "Alpha Team");
        long sessionId = startSession(alice, teamId);
        jdbcTemplate.update("update mission_sessions set status = 'COMPLETED', "
                + "completed_at = started_at + interval '60 seconds' where id = ?", sessionId);

        mvc.perform(get("/api/teams/" + teamId + "/sessions/active").session(alice))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void active_asUserOfAnotherTeam_returns403NotAMember() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession carol = loginAs("carol");
        long teamId = createTeamId(alice, "Alpha Team");
        createTeamId(carol, "Other Team");
        startSession(alice, teamId);

        mvc.perform(get("/api/teams/" + teamId + "/sessions/active").session(carol))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"))
                .andExpect(jsonPath("$.solvedPuzzleIds").doesNotExist());
    }

    @Test
    void active_withoutLogin_returns401() throws Exception {
        mvc.perform(get("/api/teams/1/sessions/active"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}