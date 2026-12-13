package com.team.mission.session;

import com.team.IntegrationTestBase;
import com.team.common.error.ForbiddenException;
import com.team.common.error.NotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SessionAccessServiceIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "villa-diodati";

    @Autowired
    private SessionAccessService sessionAccessService;

    @Autowired
    private MissionSessionRepository missionSessionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // Καθαρίζουμε τον συνδεδεμένο χρήστη και τη βάση και ΜΕΤΑ από κάθε test.
    @AfterEach
    void cleanUpAfterTest() {
        SecurityContextHolder.clearContext();
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    private void actAs(String email) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(email, null, List.of()));
    }

    private long userId(String username) {
        Long id = jdbcTemplate.queryForObject("select id from users where username = ?", Long.class, username);
        return id == null ? -1L : id;
    }

    /**
     * Η Alice (OWNER) και ο Bob (MEMBER) είναι στην ίδια ομάδα και έχουν ενεργή session.
     * Η Carol είναι μέλος μόνο μιας άλλης ομάδας. Επιστρέφει το id της session.
     */
    private long createSessionOfAlicesTeam() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        registerUser("bob@example.com", "bob", "password123");
        registerUser("carol@example.com", "carol", "password123");

        MockHttpSession alice = login("alice@example.com", "password123");
        String teamBody = createTeam(alice, "Alpha Team");
        Number teamId = field(teamBody, "$.id");
        String inviteCode = field(teamBody, "$.inviteCode");

        MockHttpSession bob = login("bob@example.com", "password123");
        joinTeam(bob, inviteCode);

        MockHttpSession carol = login("carol@example.com", "password123");
        createTeam(carol, "Other Team");

        MissionSession session = new MissionSession();
        session.setTeamId(teamId.longValue());
        session.setMissionId(MISSION);
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.setStartedBy(userId("alice"));
        return missionSessionRepository.saveAndFlush(session).getId();
    }

    @Test
    void owner_canAccessSessionOfTheirTeam() throws Exception {
        long sessionId = createSessionOfAlicesTeam();
        actAs("alice@example.com");

        MissionSession result = sessionAccessService.requireMemberAccess(sessionId);

        assertEquals(sessionId, result.getId());
    }

    @Test
    void member_canAccessSessionOfTheirTeam() throws Exception {
        long sessionId = createSessionOfAlicesTeam();
        actAs("bob@example.com");

        MissionSession result = sessionAccessService.requireMemberAccess(sessionId);

        assertEquals(sessionId, result.getId());
    }

    @Test
    void thirdUser_whoIsMemberOfAnotherTeam_isForbidden() throws Exception {
        long sessionId = createSessionOfAlicesTeam();
        actAs("carol@example.com");

        assertThrows(ForbiddenException.class, () -> sessionAccessService.requireMemberAccess(sessionId));
    }

    @Test
    void unknownSession_isNotFound() throws Exception {
        createSessionOfAlicesTeam();
        actAs("alice@example.com");

        assertThrows(NotFoundException.class, () -> sessionAccessService.requireMemberAccess(999999L));
    }
}