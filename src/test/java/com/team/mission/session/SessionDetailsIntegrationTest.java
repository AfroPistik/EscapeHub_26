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

class SessionDetailsIntegrationTest extends IntegrationTestBase {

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

    /** Ξεκινά την αποστολή μέσω του πραγματικού endpoint και επιστρέφει το id της session. */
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
    void get_asOwner_returns200WithSessionDetails() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long teamId = createTeamId(alice, "Alpha Team");
        long sessionId = startSession(alice, teamId);

        mvc.perform(get("/api/sessions/" + sessionId).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(sessionId))
                .andExpect(jsonPath("$.teamId").value(teamId))
                .andExpect(jsonPath("$.missionId").value(MISSION))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.startedAt").exists())
                .andExpect(jsonPath("$.completedAt").isEmpty())
                .andExpect(jsonPath("$.durationSeconds").isEmpty())
                .andExpect(jsonPath("$.progressPercent").isEmpty())
                .andExpect(jsonPath("$.solvedPuzzleIds").isEmpty());
    }

    @Test
    void get_asMember_returns200() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession bob = loginAs("bob");
        long teamId = createTeamId(alice, "Alpha Team");
        addMember(teamId, "bob");
        long sessionId = startSession(alice, teamId);

        mvc.perform(get("/api/sessions/" + sessionId).session(bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(sessionId));
    }

    @Test
    void get_returnsSavedProgress_soTheTeamCanResume() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long teamId = createTeamId(alice, "Alpha Team");
        long sessionId = startSession(alice, teamId);
        jdbcTemplate.update("update mission_sessions set "
                + "revealed_evidence_ids = ARRAY['ev-b', 'ev-a'], "
                + "unlocked_stage_ids = ARRAY['stage-letter'], "
                + "solved_puzzle_ids = ARRAY['p-letter'] where id = ?", sessionId);

        mvc.perform(get("/api/sessions/" + sessionId).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revealedEvidenceIds[0]").value("ev-a"))
                .andExpect(jsonPath("$.revealedEvidenceIds[1]").value("ev-b"))
                .andExpect(jsonPath("$.unlockedStageIds[0]").value("stage-letter"))
                .andExpect(jsonPath("$.solvedPuzzleIds[0]").value("p-letter"));
    }

    @Test
    void get_completedSession_returnsCompletionTimeAndDuration() throws Exception {
        MockHttpSession alice = loginAs("alice");
        long teamId = createTeamId(alice, "Alpha Team");
        long sessionId = startSession(alice, teamId);
        jdbcTemplate.update("update mission_sessions set status = 'COMPLETED', "
                + "completed_at = started_at + interval '90 seconds' where id = ?", sessionId);

        mvc.perform(get("/api/sessions/" + sessionId).session(alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.completedAt").exists())
                .andExpect(jsonPath("$.durationSeconds").value(90));
    }

    @Test
    void get_asUserOfAnotherTeam_returns403NotAMember() throws Exception {
        MockHttpSession alice = loginAs("alice");
        MockHttpSession carol = loginAs("carol");
        long teamId = createTeamId(alice, "Alpha Team");
        createTeamId(carol, "Other Team");
        long sessionId = startSession(alice, teamId);

        mvc.perform(get("/api/sessions/" + sessionId).session(carol))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"))
                .andExpect(jsonPath("$.solvedPuzzleIds").doesNotExist());
    }

    @Test
    void get_unknownSession_returns404() throws Exception {
        MockHttpSession alice = loginAs("alice");

        mvc.perform(get("/api/sessions/999999").session(alice))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void get_withoutLogin_returns401() throws Exception {
        mvc.perform(get("/api/sessions/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}