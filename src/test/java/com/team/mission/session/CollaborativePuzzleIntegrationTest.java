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
import org.junit.jupiter.api.RepeatedTest;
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

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** E6-S4 από άκρη σε άκρη: δύο μέλη της ίδιας ομάδας, γρίφος συνεργασίας «1816-MS». */
@Import(CollaborativePuzzleIntegrationTest.CollabMissionConfig.class)
class CollaborativePuzzleIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "collab-mission";

    static MissionDefinition definition() {
        return new MissionDefinition(
                MISSION, "Collaborative mission", "Μόνο για tests",
                Set.of(new Evidence("ev-collab", "Evidence", false, "local", null, "x")),
                Set.of(new Stage("stage-start", "Start", Set.of(), Set.of("p-collab"))),
                Set.of(new Puzzle("p-collab", "Δύο κομμάτια κωδικού", "1816-MS", "collaborative", Set.of())),
                Set.<Rule>of(new RevealWhen("reveal", "ev-collab", "p-collab")),
                Set.of("stage-start"),
                Set.of());
    }

    @TestConfiguration
    static class CollabMissionConfig {
        @Bean
        @Primary
        MissionDefinitionProvider collabMissionDefinitionProvider() {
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
    private MockHttpSession bob;
    private long sessionId;

    @BeforeEach
    void createSessionForTwoMembers() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        registerUser("bob@example.com", "bob", "password123");
        alice = login("alice@example.com", "password123");
        bob = login("bob@example.com", "password123");

        String team = createTeam(alice, "Alpha Team");
        long teamId = ((Number) field(team, "$.id")).longValue();
        String inviteCode = field(team, "$.inviteCode");
        joinTeam(bob, inviteCode);

        MissionSession session = new MissionSession();
        session.setTeamId(teamId);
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

    private ResultActions submit(MockHttpSession who, String answer) throws Exception {
        return mvc.perform(post("/api/sessions/" + sessionId + "/answers").session(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"puzzleId\": \"p-collab\", \"answer\": \"" + answer + "\"}"));
    }

    private String statusFor(MockHttpSession who) throws Exception {
        return mvc.perform(get("/api/sessions/" + sessionId + "/collaborative/p-collab").session(who))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private int contributionCount() {
        return jdbcTemplate.queryForObject(
                "select count(*) from collaborative_contributions where session_id = ?",
                Integer.class, sessionId);
    }

    private int solvedCount() {
        return jdbcTemplate.queryForObject(
                "select cardinality(solved_puzzle_ids) from mission_sessions where id = ?",
                Integer.class, sessionId);
    }

    @Test
    void oneUser_cannotSolveAlone() throws Exception {
        submit(alice, "PART_A:1816").andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("WAITING_FOR_PARTNER"))
                .andExpect(jsonPath("$.totalParts").value(2));
        submit(alice, "PART_B:MS").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_CONTRIBUTED"));

        assertEquals(0, solvedCount());
        assertEquals(1, contributionCount());
    }

    @Test
    void twoDifferentUsers_solveThePuzzle_withoutPlayingAtTheSameTime() throws Exception {
        submit(alice, "PART_A:1816").andExpect(status().isOk());
        // Ο Bob συνδέεται αργότερα και δίνει το άλλο κομμάτι.
        submit(bob, "PART_B:MS").andExpect(status().isOk())
                .andExpect(jsonPath("$.solvedPuzzleIds[0]").value("p-collab"))
                .andExpect(jsonPath("$.revealedEvidenceIds[0]").value("ev-collab"));

        assertEquals(2, contributionCount());
        assertEquals(1, solvedCount());
    }

    @Test
    void wrongPiece_returns422_andIsNotSaved() throws Exception {
        submit(alice, "PART_A:1818").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INCORRECT_ANSWER"));

        assertEquals(0, contributionCount());
    }

    @Test
    void partTakenByTeammate_returns409() throws Exception {
        submit(alice, "PART_A:1816").andExpect(status().isOk());
        submit(bob, "PART_A:1816").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PART_ALREADY_TAKEN"));
    }

    @Test
    void status_showsWaitingForPartner_andWhichPartIsMine() throws Exception {
        String before = statusFor(alice);
        assertEquals("NOT_STARTED", (String) field(before, "$.state"));

        submit(alice, "PART_A:1816").andExpect(status().isOk());

        String forAlice = statusFor(alice);
        assertEquals("WAITING_FOR_PARTNER", (String) field(forAlice, "$.state"));
        assertEquals("PART_A", (String) field(forAlice, "$.myPartId"));

        String forBob = statusFor(bob);
        assertEquals("WAITING_FOR_PARTNER", (String) field(forBob, "$.state"));
        Object bobsPart = field(forBob, "$.myPartId");
        assertNull(bobsPart);
    }

    @Test
    void simultaneousContributions_solveTheSessionExactlyOnce() throws Exception {
        CyclicBarrier together = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = pool.submit(() -> submitAtSameTime(alice, "PART_A:1816", together));
            Future<Integer> second = pool.submit(() -> submitAtSameTime(bob, "PART_B:MS", together));

            assertEquals(200, first.get(20, TimeUnit.SECONDS));
            assertEquals(200, second.get(20, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }

        assertEquals(2, contributionCount());
        assertEquals(1, solvedCount());
    }

    @RepeatedTest(20)
    void samePartSubmittedSimultaneously_oneGets409_andNoDuplicate() throws Exception {
        CyclicBarrier together = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = pool.submit(() -> submitAtSameTime(alice, "PART_A:1816", together));
            Future<Integer> second = pool.submit(() -> submitAtSameTime(bob, "PART_A:1816", together));

            List<Integer> statuses = List.of(
                            first.get(20, TimeUnit.SECONDS),
                            second.get(20, TimeUnit.SECONDS))
                    .stream().sorted().toList();

            assertEquals(List.of(200, 409), statuses);
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, contributionCount());
        assertEquals(0, solvedCount());
    }

    private int submitAtSameTime(MockHttpSession who, String answer, CyclicBarrier together) throws Exception {
        together.await(10, TimeUnit.SECONDS);
        return submit(who, answer).andReturn().getResponse().getStatus();
    }
}