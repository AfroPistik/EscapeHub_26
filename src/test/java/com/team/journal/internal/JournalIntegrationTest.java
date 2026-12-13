package com.team.journal.internal;

import com.team.IntegrationTestBase;
import com.team.mission.api.MissionState;
import com.team.mission.model.Status;
import com.team.mission.session.MissionSession;
import com.team.mission.session.MissionSessionRepository;
import com.team.mission.session.MissionSessionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;

import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end: πραγματικό stateOf, πραγματική βάση, πραγματικό session access.
 * (Τα unit tests του service χρησιμοποιούν mock SessionStateReader.)
 */
class JournalIntegrationTest extends IntegrationTestBase {

    @Autowired MissionSessionRepository sessions;
    @Autowired JdbcTemplate jdbc;

    MockHttpSession alice;
    MockHttpSession bob;
    MockHttpSession mallory;
    long sessionId;

    @BeforeEach
    void setUpTeamAndSession() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        registerUser("bob@example.com", "bob", "password123");
        registerUser("mallory@example.com", "mallory", "password123");
        alice = login("alice@example.com", "password123");
        bob = login("bob@example.com", "password123");
        mallory = login("mallory@example.com", "password123");

        String team = createTeam(alice, "Alpha Team");
        Number teamId = field(team, "$.id");
        String inviteCode = field(team, "$.inviteCode");
        joinTeam(bob, inviteCode);

        Long aliceId = jdbc.queryForObject("select id from users where username = 'alice'", Long.class);
        MissionSession session = new MissionSession();
        session.setTeamId(teamId.longValue());
        session.setMissionId("villa-diodati");
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.setStartedBy(aliceId);
        session.updateProgress(new MissionState(
                Set.of("letter-shelley"), Set.of("stage-1"), Set.of(), Status.ACTIVE));
        sessionId = sessions.saveAndFlush(session).getId();
    }

    private org.springframework.test.web.servlet.ResultActions addEntry(MockHttpSession who, String evidenceId)
            throws Exception {
        return mvc.perform(post("/api/sessions/{id}/journal", sessionId)
                .session(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"evidenceId\":\"" + evidenceId + "\"}"));
    }

    @Test
    void revealedEvidence_addedByOneMember_isVisibleToAnotherMember() throws Exception {
        addEntry(alice, "letter-shelley")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.evidenceId").value("letter-shelley"));

        mvc.perform(get("/api/sessions/{id}/journal", sessionId).session(bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].evidenceId").value("letter-shelley"));
    }

    @Test
    void unrevealedEvidence_returns422WithErrorCode() throws Exception {
        addEntry(alice, "secret-diary")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EVIDENCE_NOT_REVEALED"));
    }

    @Test
    void sameEvidenceTwice_returns409() throws Exception {
        addEntry(alice, "letter-shelley").andExpect(status().isCreated());

        addEntry(bob, "letter-shelley")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EVIDENCE_ALREADY_IN_JOURNAL"));
    }

    @Test
    void completedMission_doesNotAcceptNewEntries() throws Exception {
        MissionSession session = sessions.findById(sessionId).orElseThrow();
        session.setStatus(MissionSessionStatus.COMPLETED);
        sessions.saveAndFlush(session);

        addEntry(alice, "letter-shelley")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_ACTIVE"));
    }

    @Test
    void nonMember_getsForbiddenOnBothEndpoints() throws Exception {
        addEntry(mallory, "letter-shelley").andExpect(status().isForbidden());
        mvc.perform(get("/api/sessions/{id}/journal", sessionId).session(mallory))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownSession_returns404() throws Exception {
        mvc.perform(get("/api/sessions/{id}/journal", 999_999L).session(alice))
                .andExpect(status().isNotFound());
    }
}
