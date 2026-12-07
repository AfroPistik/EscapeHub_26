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

class MissionStartIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "villa-diodati";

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

    private int sessionCount() {
        Integer count = jdbcTemplate.queryForObject("select count(*) from mission_sessions", Integer.class);
        return count == null ? 0 : count;
    }

    private String body(long teamId) {
        return "{\"teamId\": " + teamId + "}";
    }

    @Test
    void start_asOwner_returns201AndCreatesActiveSession() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long teamId = createTeamId(alice, "Alpha Team");

        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(teamId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.teamId").value(teamId))
                .andExpect(jsonPath("$.missionId").value(MISSION))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.startedAt").exists());

        assertEquals(1, sessionCount());
    }

    @Test
    void start_whenActiveSessionExists_returns200WithSameSessionAndDoesNotCreateSecondOne() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long teamId = createTeamId(alice, "Alpha Team");
        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(alice).contentType(MediaType.APPLICATION_JSON).content(body(teamId)))
                .andExpect(status().isCreated());
        Long existingSessionId = jdbcTemplate.queryForObject("select id from mission_sessions", Long.class);

        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(alice).contentType(MediaType.APPLICATION_JSON).content(body(teamId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(existingSessionId))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertEquals(1, sessionCount());
    }

    @Test
    void start_afterPreviousSessionCompleted_returns201() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long teamId = createTeamId(alice, "Alpha Team");
        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(alice).contentType(MediaType.APPLICATION_JSON).content(body(teamId)))
                .andExpect(status().isCreated());
        jdbcTemplate.update("update mission_sessions set status = 'COMPLETED'");

        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(alice).contentType(MediaType.APPLICATION_JSON).content(body(teamId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertEquals(2, sessionCount());
    }

    @Test
    void start_asMember_returns403Forbidden() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession bob = loginAs("bob");
        long teamId = createTeamId(alice, "Alpha Team");
        addMember(teamId, "bob");

        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(bob).contentType(MediaType.APPLICATION_JSON).content(body(teamId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertEquals(0, sessionCount());
    }

    @Test
    void start_asNonMember_returns403NotAMember() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession bob = loginAs("bob");
        long teamId = createTeamId(alice, "Alpha Team");

        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(bob).contentType(MediaType.APPLICATION_JSON).content(body(teamId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));

        assertEquals(0, sessionCount());
    }

    @Test
    void start_whenMissionDoesNotExist_returns404() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long teamId = createTeamId(alice, "Alpha Team");

        mvc.perform(post("/api/missions/does-not-exist/start")
                        .session(alice).contentType(MediaType.APPLICATION_JSON).content(body(teamId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        assertEquals(0, sessionCount());
    }

    @Test
    void start_whenTeamDoesNotExist_returns404() throws Exception {
        MockHttpSession alice = loginAs("alice");

        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(alice).contentType(MediaType.APPLICATION_JSON).content(body(9999)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEAM_NOT_FOUND"));
    }

    @Test
    void start_withoutTeamId_returns400() throws Exception {
        MockHttpSession alice = loginAs("alice");

        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(alice).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void start_withoutLogin_returns401() throws Exception {
        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .contentType(MediaType.APPLICATION_JSON).content(body(1)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}