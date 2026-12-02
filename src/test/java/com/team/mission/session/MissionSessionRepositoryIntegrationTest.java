package com.team.mission.session;

import com.team.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MissionSessionRepositoryIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "villa-diodati";

    @Autowired
    private MissionSessionRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // Καθαρίζουμε τη βάση και ΜΕΤΑ από κάθε test (το CASCADE σβήνει και τα mission_sessions).
    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    private Long createTeamAsAlice() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        MockHttpSession alice = login("alice@example.com", "password123");
        String body = createTeam(alice, "Alpha Team");
        Number id = field(body, "$.id");
        return id.longValue();
    }

    private Long aliceId() {
        return jdbcTemplate.queryForObject("select id from users where username = 'alice'", Long.class);
    }

    private MissionSession session(Long teamId, String missionId, MissionSessionStatus status) {
        MissionSession session = new MissionSession();
        session.setTeamId(teamId);
        session.setMissionId(missionId);
        session.setStatus(status);
        session.setStartedBy(aliceId());
        return session;
    }

    @Test
    void save_fillsStartedAtFromTheDatabase() throws Exception {
        Long teamId = createTeamAsAlice();

        MissionSession saved = repository.saveAndFlush(session(teamId, MISSION, MissionSessionStatus.ACTIVE));

        assertNotNull(saved.getId());
        assertNotNull(saved.getStartedAt());
    }

    @Test
    void exists_whenActiveSessionExists_returnsTrue() throws Exception {
        Long teamId = createTeamAsAlice();
        repository.saveAndFlush(session(teamId, MISSION, MissionSessionStatus.ACTIVE));

        assertTrue(repository.existsByTeamIdAndMissionIdAndStatus(teamId, MISSION, MissionSessionStatus.ACTIVE));
    }

    @Test
    void exists_whenNoSessionOrOtherMission_returnsFalse() throws Exception {
        Long teamId = createTeamAsAlice();
        repository.saveAndFlush(session(teamId, "other-mission", MissionSessionStatus.ACTIVE));

        assertFalse(repository.existsByTeamIdAndMissionIdAndStatus(teamId, MISSION, MissionSessionStatus.ACTIVE));
    }

    @Test
    void exists_whenOnlyCompletedSession_returnsFalse() throws Exception {
        Long teamId = createTeamAsAlice();
        repository.saveAndFlush(session(teamId, MISSION, MissionSessionStatus.COMPLETED));

        assertFalse(repository.existsByTeamIdAndMissionIdAndStatus(teamId, MISSION, MissionSessionStatus.ACTIVE));
    }

    @Test
    void save_secondActiveSessionForSameTeamAndMission_isRejectedByTheDatabase() throws Exception {
        Long teamId = createTeamAsAlice();
        repository.saveAndFlush(session(teamId, MISSION, MissionSessionStatus.ACTIVE));

        assertThrows(DataIntegrityViolationException.class,
                () -> repository.saveAndFlush(session(teamId, MISSION, MissionSessionStatus.ACTIVE)));
    }

    @Test
    void save_newActiveSessionAfterCompletedOne_isAllowed() throws Exception {
        Long teamId = createTeamAsAlice();
        repository.saveAndFlush(session(teamId, MISSION, MissionSessionStatus.COMPLETED));

        MissionSession saved = repository.saveAndFlush(session(teamId, MISSION, MissionSessionStatus.ACTIVE));

        assertNotNull(saved.getId());
    }
}