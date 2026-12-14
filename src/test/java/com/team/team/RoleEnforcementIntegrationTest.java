package com.team.team;

import com.team.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Κανόνες ρόλων (OWNER / MEMBER / μη μέλος) που δεν καλύπτονταν από άλλα tests (#227).
 * Σε κάθε απόρριψη ελέγχεται ότι η βάση δεν άλλαξε.
 *
 * Ομάδα "Alpha Team": alice (OWNER), bob και charlie (MEMBER).
 * Η dave είναι OWNER μιας άλλης ομάδας: ο ρόλος σε άλλη ομάδα δεν δίνει δικαιώματα εδώ.
 */
class RoleEnforcementIntegrationTest extends IntegrationTestBase {

    private static final String PASSWORD = "password123";
    private static final String MISSION = "villa-diodati";
    private static final int ALPHA_MEMBERS = 3;

    private record Scenario(MockHttpSession alice, MockHttpSession bob, MockHttpSession dave,
                            long teamId, long bobId, long charlieId) {
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    private Scenario createScenario() throws Exception {
        registerUser("alice@example.com", "alice", PASSWORD);
        registerUser("bob@example.com", "bob", PASSWORD);
        registerUser("charlie@example.com", "charlie", PASSWORD);
        registerUser("dave@example.com", "dave", PASSWORD);
        MockHttpSession alice = login("alice@example.com", PASSWORD);
        MockHttpSession bob = login("bob@example.com", PASSWORD);
        MockHttpSession charlie = login("charlie@example.com", PASSWORD);
        MockHttpSession dave = login("dave@example.com", PASSWORD);

        String teamBody = createTeam(alice, "Alpha Team");
        long teamId = ((Number) field(teamBody, "$.id")).longValue();
        String inviteCode = field(teamBody, "$.inviteCode");
        joinTeam(bob, inviteCode);
        joinTeam(charlie, inviteCode);
        createTeam(dave, "Other Team");

        return new Scenario(alice, bob, dave, teamId, userId("bob"), userId("charlie"));
    }

    private long userId(String username) {
        Long id = jdbcTemplate.queryForObject("select id from users where username = ?", Long.class, username);
        return id == null ? -1L : id;
    }

    private int memberCount(long teamId) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from team_members where team_id = ?", Integer.class, teamId);
        return count == null ? 0 : count;
    }

    private boolean isMember(long teamId, long userId) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from team_members where team_id = ? and user_id = ?", Integer.class, teamId, userId);
        return count != null && count == 1;
    }

    private int sessionCount() {
        Integer count = jdbcTemplate.queryForObject("select count(*) from mission_sessions", Integer.class);
        return count == null ? 0 : count;
    }

    // ---------- DELETE /api/teams/{id}/members/me ----------

    @Test
    void leave_asNonMember_returns403NotAMember_andMembershipsAreUnchanged() throws Exception {
        Scenario s = createScenario();

        mvc.perform(delete("/api/teams/" + s.teamId() + "/members/me").session(s.dave()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));

        assertEquals(ALPHA_MEMBERS, memberCount(s.teamId()));
    }

    @Test
    void leave_asOwner_returns409_andOwnerStaysOwner() throws Exception {
        Scenario s = createScenario();

        mvc.perform(delete("/api/teams/" + s.teamId() + "/members/me").session(s.alice()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OWNER_CANNOT_LEAVE"));

        assertEquals(ALPHA_MEMBERS, memberCount(s.teamId()));
        String role = jdbcTemplate.queryForObject(
                "select role from team_members where team_id = ? and user_id = (select id from users where username = 'alice')",
                String.class, s.teamId());
        assertEquals("OWNER", role);
    }

    // ---------- DELETE /api/teams/{id}/members/{userId} (μόνο OWNER) ----------

    @Test
    void removeMember_asMember_cannotRemoveAnotherMember_returns403Forbidden() throws Exception {
        Scenario s = createScenario();

        mvc.perform(delete("/api/teams/" + s.teamId() + "/members/" + s.charlieId()).session(s.bob()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        assertEquals(ALPHA_MEMBERS, memberCount(s.teamId()));
    }

    @Test
    void removeMember_asOwnerOfAnotherTeam_returns403NotAMember() throws Exception {
        Scenario s = createScenario();

        mvc.perform(delete("/api/teams/" + s.teamId() + "/members/" + s.bobId()).session(s.dave()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));

        assertEquals(true, isMember(s.teamId(), s.bobId()));
        assertEquals(ALPHA_MEMBERS, memberCount(s.teamId()));
    }

    // ---------- POST /api/missions/{id}/start (μόνο OWNER) ----------

    @Test
    void start_asOwnerOfAnotherTeam_returns403NotAMember_andCreatesNoSession() throws Exception {
        Scenario s = createScenario();

        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(s.dave())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\": " + s.teamId() + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));

        assertEquals(0, sessionCount());
    }

    @Test
    void start_withoutLogin_returns401_andCreatesNoSession() throws Exception {
        Scenario s = createScenario();

        mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\": " + s.teamId() + "}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        assertEquals(0, sessionCount());
    }
}