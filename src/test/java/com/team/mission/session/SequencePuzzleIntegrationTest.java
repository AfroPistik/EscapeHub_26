package com.team.mission.session;

import com.team.IntegrationTestBase;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.MissionEngine;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Rule;
import com.team.mission.model.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E6-S3 από άκρη σε άκρη: endpoint → service → βάση, με δοκιμαστική αποστολή A→B→C. */
@Import(SequencePuzzleIntegrationTest.SequenceMissionConfig.class)
class SequencePuzzleIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "sequence-mission";

    static MissionDefinition definition() {
        return new MissionDefinition(
                MISSION, "Sequence mission", "Μόνο για tests",
                Set.of(new Evidence("ev-seq", "Evidence", false, "local", null, "x")),
                Set.of(new Stage("stage-start", "Start", Set.of(), Set.of("p-seq"))),
                Set.of(new Puzzle("p-seq", "A, B, C", "A->B->C", "sequence", Set.of())),
                Set.<Rule>of(new RevealWhen("reveal", "ev-seq", "p-seq")),
                Set.of("stage-start"),
                Set.of());
    }

    @TestConfiguration
    static class SequenceMissionConfig {
        @Bean
        @Primary
        MissionDefinitionProvider sequenceMissionDefinitionProvider() {
            return id -> MISSION.equals(id) ? Optional.of(definition()) : Optional.empty();
        }
    }

    @Autowired
    private MissionSessionRepository missionSessionRepository;

    @Autowired
    private MissionEngine engine;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockHttpSession alice;
    private long sessionId;

    @BeforeEach
    void createSession() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        alice = login("alice@example.com", "password123");
        Number teamId = field(createTeam(alice, "Alpha Team"), "$.id");

        MissionSession session = new MissionSession();
        session.setTeamId(teamId.longValue());
        session.setMissionId(MISSION);
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.setStartedBy(jdbcTemplate.queryForObject(
                "select id from users where username = 'alice'", Long.class));
        session.updateProgress(engine.initialState(definition()));
        sessionId = missionSessionRepository.saveAndFlush(session).getId();
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    private ResultActions submit(String step) throws Exception {
        return mvc.perform(post("/api/sessions/" + sessionId + "/answers").session(alice)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"puzzleId\": \"p-seq\", \"answer\": \"" + step + "\"}"));
    }

    private int savedSteps() {
        return jdbcTemplate.queryForObject(
                "select completed_steps from sequence_progress where session_id = ? and puzzle_id = 'p-seq'",
                Integer.class, sessionId);
    }

    @Test
    void correctOrder_solvesThePuzzle_andRevealsEvidence() throws Exception {
        submit("A").andExpect(status().isOk()).andExpect(jsonPath("$.completedSteps").value(1));
        submit("B").andExpect(status().isOk()).andExpect(jsonPath("$.completedSteps").value(2));
        submit("C").andExpect(status().isOk())
                .andExpect(jsonPath("$.solvedPuzzleIds[0]").value("p-seq"))
                .andExpect(jsonPath("$.revealedEvidenceIds[0]").value("ev-seq"));
    }

    @Test
    void wrongOrder_returns422_andResetsSavedProgress() throws Exception {
        submit("A").andExpect(status().isOk());
        submit("C").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INCORRECT_ANSWER"));
        assertEquals(0, savedSteps());
    }

    @Test
    void partialOrder_isSaved_andPuzzleStaysUnsolved() throws Exception {
        submit("A").andExpect(status().isOk());
        submit("B").andExpect(status().isOk()).andExpect(jsonPath("$.totalSteps").value(3));
        assertEquals(2, savedSteps());
        assertEquals(0, jdbcTemplate.queryForObject(
                "select cardinality(solved_puzzle_ids) from mission_sessions where id = ?",
                Integer.class, sessionId));
    }

    @Test
    void wholeSolutionAtOnce_cannotBypassTheSteps() throws Exception {
        submit("A->B->C").andExpect(status().isUnprocessableContent());
    }
}


