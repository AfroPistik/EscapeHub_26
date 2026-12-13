package com.team.mission.session;

import com.team.IntegrationTestBase;
import com.team.mission.api.MissionState;
import com.team.mission.model.Status;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import com.team.common.error.NotFoundException;
import com.team.mission.api.SessionSnapshot;
import com.team.mission.api.SessionStateReader;

import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;


class MissionSessionProgressIntegrationTest extends IntegrationTestBase {

    @Autowired
    private MissionSessionRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SessionStateReader sessionStateReader;

    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    private MissionSession newActiveSession() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        MockHttpSession alice = login("alice@example.com", "password123");
        Number teamId = field(createTeam(alice, "Alpha Team"), "$.id");
        Long aliceId = jdbcTemplate.queryForObject(
                "select id from users where username = 'alice'", Long.class);

        MissionSession session = new MissionSession();
        session.setTeamId(teamId.longValue());
        session.setMissionId("villa-diodati");
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.setStartedBy(aliceId);
        return repository.saveAndFlush(session);
    }

    @Test
    void newSession_hasEmptyProgress() throws Exception {
        MissionSession saved = newActiveSession();

        MissionState state = repository.findById(saved.getId()).orElseThrow().toState();

        assertEquals(new MissionState(Set.of(), Set.of(), Set.of(), Status.ACTIVE), state);
    }

    @Test
    void updatedProgress_isReadBackFromTheDatabase() throws Exception {
        MissionSession saved = newActiveSession();
        MissionState progress = new MissionState(
                Set.of("ev-letter", "ev-book"),
                Set.of("stage-letter", "stage-book"),
                Set.of("p-letter"),
                Status.ACTIVE);

        saved.updateProgress(progress);
        repository.saveAndFlush(saved);

        // Νέα ανάγνωση από τη βάση, όχι το αντικείμενο που έχουμε στη μνήμη.
        MissionState readBack = repository.findById(saved.getId()).orElseThrow().toState();

        assertEquals(progress, readBack);
    }

    @Test
    void snapshotOf_returnsTeamMissionAndSavedState() throws Exception {
        MissionSession saved = newActiveSession();
        MissionState progress = new MissionState(
                Set.of("ev-letter"), Set.of("stage-letter"), Set.of("p-letter"), Status.ACTIVE);
        saved.updateProgress(progress);
        repository.saveAndFlush(saved);

        SessionSnapshot snapshot = sessionStateReader.snapshotOf(saved.getId());

        assertEquals(saved.getId(), snapshot.sessionId());
        assertEquals(saved.getTeamId(), snapshot.teamId());
        assertEquals("villa-diodati", snapshot.missionId());
        assertEquals(progress, snapshot.state());
    }

    @Test
    void stateOf_returnsSavedState() throws Exception {
        MissionSession saved = newActiveSession();
        MissionState progress = new MissionState(
                Set.of("ev-letter"), Set.of("stage-letter"), Set.of("p-letter"), Status.ACTIVE);
        saved.updateProgress(progress);
        repository.saveAndFlush(saved);

        assertEquals(progress, sessionStateReader.stateOf(saved.getId()));
    }

    @Test
    void stateOf_unknownSession_throwsNotFound() {
        assertThrows(NotFoundException.class, () -> sessionStateReader.stateOf(999_999L));
    }

    @Test
    void snapshotOf_unknownSession_throwsNotFound() {
        assertThrows(NotFoundException.class, () -> sessionStateReader.snapshotOf(999_999L));
    }
}