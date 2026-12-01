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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MembershipRemoveIntegrationTest extends IntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    private record Setup(MockHttpSession owner, MockHttpSession member, long teamId, long ownerId, long memberId) {
    }

    private long userId(String username) {
        return jdbcTemplate.queryForObject("select id from users where username = ?", Long.class, username);
    }

    private Setup createTeamWithOwnerAndMember() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        MockHttpSession ownerSession = login("alice@example.com", "password123");
        String teamBody = createTeam(ownerSession, "Escape Masters");
        Number teamId = field(teamBody, "$.id");
        String inviteCode = field(teamBody, "$.inviteCode");

        registerUser("bob@example.com", "bob", "password123");
        MockHttpSession memberSession = login("bob@example.com", "password123");

        mvc.perform(post("/api/teams/join")
                        .session(memberSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inviteCode\":\"%s\"}".formatted(inviteCode)))
                .andExpect(status().isOk());

        return new Setup(ownerSession, memberSession, teamId.longValue(), userId("alice"), userId("bob"));
    }

    @Test
    void removeMember_asOwner_returns204AndDeletesMember() throws Exception {
        Setup s = createTeamWithOwnerAndMember();

        mvc.perform(delete("/api/teams/{id}/members/{userId}", s.teamId(), s.memberId())
                        .session(s.owner()))
                .andExpect(status().isNoContent());

        Integer membersCount = jdbcTemplate.queryForObject(
                "select count(*) from team_members where team_id = ?", Integer.class, s.teamId());
        Integer removedCount = jdbcTemplate.queryForObject(
                "select count(*) from team_members where team_id = ? and user_id = ?",
                Integer.class, s.teamId(), s.memberId());

        assertEquals(1, membersCount);
        assertEquals(0, removedCount);
    }

    @Test
    void removeMember_asMember_returns403AndKeepsMembers() throws Exception {
        Setup s = createTeamWithOwnerAndMember();

        mvc.perform(delete("/api/teams/{id}/members/{userId}", s.teamId(), s.ownerId())
                        .session(s.member()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        Integer membersCount = jdbcTemplate.queryForObject(
                "select count(*) from team_members where team_id = ?", Integer.class, s.teamId());

        assertEquals(2, membersCount);
    }

    @Test
    void removeMember_ownerRemovesSelf_returns409() throws Exception {
        Setup s = createTeamWithOwnerAndMember();

        mvc.perform(delete("/api/teams/{id}/members/{userId}", s.teamId(), s.ownerId())
                        .session(s.owner()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OWNER_CANNOT_REMOVE_SELF"));

        Integer membersCount = jdbcTemplate.queryForObject(
                "select count(*) from team_members where team_id = ?", Integer.class, s.teamId());

        assertEquals(2, membersCount);
    }

    @Test
    void removeMember_targetIsNotMember_returns404() throws Exception {
        Setup s = createTeamWithOwnerAndMember();
        registerUser("carol@example.com", "carol", "password123");
        long carolId = userId("carol");

        mvc.perform(delete("/api/teams/{id}/members/{userId}", s.teamId(), carolId)
                        .session(s.owner()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
    }

    @Test
    void removeMember_teamDoesNotExist_returns404() throws Exception {
        Setup s = createTeamWithOwnerAndMember();

        mvc.perform(delete("/api/teams/{id}/members/{userId}", 999999L, s.memberId())
                        .session(s.owner()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEAM_NOT_FOUND"));
    }

    @Test
    void removeMember_removedUserLosesAccessToTeam_returns403() throws Exception {
        Setup s = createTeamWithOwnerAndMember();

        mvc.perform(delete("/api/teams/{id}/members/{userId}", s.teamId(), s.memberId())
                        .session(s.owner()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/teams/{id}", s.teamId())
                        .session(s.member()))
                .andExpect(status().isForbidden());
    }

    @Test
    void removeMember_withoutLogin_returns401() throws Exception {
        mvc.perform(delete("/api/teams/{id}/members/{userId}", 1L, 2L))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
