package com.team.journal.internal;

import com.team.IntegrationTestBase;
import com.team.mission.api.MissionState;
import com.team.mission.model.Status;
import com.team.mission.session.MissionSession;
import com.team.mission.session.MissionSessionRepository;
import com.team.mission.session.MissionSessionStatus;
import com.team.mission.session.TestMissionDefinitionConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Set;

import static com.team.mission.session.TestMissionDefinitionConfig.TEST_MISSION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * E4-S3 end-to-end με τον ορισμό test-mission: το stage-final ξεκλειδώνει όταν
 * ο παίκτης συνδέσει τα ev-a και ev-b (RequiresAll στα δύο στοιχεία).
 */
@Import(TestMissionDefinitionConfig.class)
class JournalLinkIntegrationTest extends IntegrationTestBase {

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
        joinTeam(bob, field(team, "$.inviteCode"));

        Long aliceId = jdbc.queryForObject("select id from users where username = 'alice'", Long.class);
        MissionSession session = new MissionSession();
        session.setTeamId(teamId.longValue());
        session.setMissionId(TEST_MISSION);
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.setStartedBy(aliceId);
        session.updateProgress(new MissionState(
                Set.of("ev-a", "ev-b"), Set.of("stage-start"), Set.of(), Status.ACTIVE));
        sessionId = sessions.saveAndFlush(session).getId();
    }

    private ResultActions addToJournal(MockHttpSession who, String evidenceId) throws Exception {
        return mvc.perform(post("/api/sessions/{id}/journal", sessionId)
                .session(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"evidenceId\":\"" + evidenceId + "\"}"));
    }

    private ResultActions link(MockHttpSession who, String first, String second) throws Exception {
        return mvc.perform(post("/api/sessions/{id}/journal/links", sessionId)
                .session(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstEvidenceId\":\"" + first + "\",\"secondEvidenceId\":\"" + second + "\"}"));
    }

    private ResultActions note(MockHttpSession who, String evidenceIdOrNull, String content) throws Exception {
        String evidence = evidenceIdOrNull == null ? "" : "\"evidenceId\":\"" + evidenceIdOrNull + "\",";
        return mvc.perform(post("/api/sessions/{id}/journal/notes", sessionId)
                .session(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{" + evidence + "\"content\":\"" + content + "\"}"));
    }

    private void journalBoth() throws Exception {
        addToJournal(alice, "ev-a").andExpect(status().isCreated());
        addToJournal(bob, "ev-b").andExpect(status().isCreated());
    }

    private boolean stageUnlockedInDb(String stageId) {
        Boolean unlocked = jdbc.queryForObject(
                "select ? = ANY(unlocked_stage_ids) from mission_sessions where id = ?",
                Boolean.class, stageId, sessionId);
        return Boolean.TRUE.equals(unlocked);
    }

    @Test
    void linkingTwoJournaledEvidences_unlocksStage_andIsVisibleToTeammate() throws Exception {
        journalBoth();
        assertThat(stageUnlockedInDb("stage-final")).isFalse();

        // ανάποδη σειρά: αποθηκεύεται κανονικοποιημένη (ev-a, ev-b)
        link(alice, "ev-b", "ev-a")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.link.firstEvidenceId").value("ev-a"))
                .andExpect(jsonPath("$.link.secondEvidenceId").value("ev-b"))
                .andExpect(jsonPath("$.newlyUnlockedStageIds[0]").value("stage-final"));

        assertThat(stageUnlockedInDb("stage-final")).isTrue();

        mvc.perform(get("/api/sessions/{id}/journal/links", sessionId).session(bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].firstEvidenceId").value("ev-a"));
    }

    @Test
    void sameLinkReversed_returns409() throws Exception {
        journalBoth();
        link(alice, "ev-a", "ev-b").andExpect(status().isCreated());

        link(bob, "ev-b", "ev-a")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EVIDENCE_ALREADY_LINKED"));
    }

    @Test
    void linkToItself_returns400() throws Exception {
        journalBoth();
        link(alice, "ev-a", "ev-a")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void revealedButNotJournaled_returns409() throws Exception {
        addToJournal(alice, "ev-a").andExpect(status().isCreated());

        link(alice, "ev-a", "ev-b")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EVIDENCE_NOT_IN_JOURNAL"));
        assertThat(stageUnlockedInDb("stage-final")).isFalse();
    }

    @Test
    void unrevealedEvidence_returns422_andNothingIsSaved() throws Exception {
        addToJournal(alice, "ev-a").andExpect(status().isCreated());

        link(alice, "ev-a", "ev-x")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EVIDENCE_NOT_REVEALED"));

        Integer count = jdbc.queryForObject("select count(*) from evidence_links", Integer.class);
        assertThat(count).isZero();
    }

    @Test
    void completedMission_doesNotAcceptLinksOrNotes() throws Exception {
        journalBoth();
        MissionSession session = sessions.findById(sessionId).orElseThrow();
        session.setStatus(MissionSessionStatus.COMPLETED);
        sessions.saveAndFlush(session);

        link(alice, "ev-a", "ev-b")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_ACTIVE"));
        note(alice, null, "αργά")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_ACTIVE"));
    }

    @Test
    void note_addedByOneMember_isVisibleToAnother() throws Exception {
        journalBoth();

        note(alice, "ev-a", "Η υπογραφή φαίνεται ύποπτη")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.evidenceId").value("ev-a"))
                .andExpect(jsonPath("$.content").value("Η υπογραφή φαίνεται ύποπτη"));
        note(bob, null, "Γενική σημείωση").andExpect(status().isCreated());

        mvc.perform(get("/api/sessions/{id}/journal/notes", sessionId).session(bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].content").value("Η υπογραφή φαίνεται ύποπτη"))
                .andExpect(jsonPath("$[1].evidenceId").doesNotExist());
    }

    @Test
    void note_onUnrevealedEvidence_returns422() throws Exception {
        note(alice, "ev-x", "x")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EVIDENCE_NOT_REVEALED"));
    }

    @Test
    void nonMember_getsForbiddenOnAllEndpoints() throws Exception {
        journalBoth();

        link(mallory, "ev-a", "ev-b").andExpect(status().isForbidden());
        note(mallory, null, "x").andExpect(status().isForbidden());
        mvc.perform(get("/api/sessions/{id}/journal/links", sessionId).session(mallory))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/sessions/{id}/journal/notes", sessionId).session(mallory))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownSession_returns404() throws Exception {
        mvc.perform(get("/api/sessions/{id}/journal/links", 999_999L).session(alice))
                .andExpect(status().isNotFound());
    }

    /** Το μοναδικό ευρετήριο της βάσης κρατά το (A,B) = (B,A) ακόμα κι αν παρακαμφθεί το service. */
    @Test
    void database_rejectsReversedDuplicatePair() {
        Long aliceId = jdbc.queryForObject("select id from users where username = 'alice'", Long.class);
        String insert = "insert into evidence_links (session_id, first_evidence_id, second_evidence_id, created_by)"
                + " values (?, ?, ?, ?)";
        jdbc.update(insert, sessionId, "ev-a", "ev-b", aliceId);

        assertThatThrownBy(() -> jdbc.update(insert, sessionId, "ev-b", "ev-a", aliceId))
                .isInstanceOf(DuplicateKeyException.class);
    }
}
