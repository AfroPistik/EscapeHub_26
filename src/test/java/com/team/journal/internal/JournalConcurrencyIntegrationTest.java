package com.team.journal.internal;

import com.team.IntegrationTestBase;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.MissionState;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RequiresAll;
import com.team.mission.model.Rule;
import com.team.mission.model.Stage;
import com.team.mission.model.Status;
import com.team.mission.session.MissionSession;
import com.team.mission.session.MissionSessionRepository;
import com.team.mission.session.MissionSessionStatus;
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
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * E4-S4: δύο μέλη γράφουν ταυτόχρονα στο ημερολόγιο. Το stage-1 ξεκλειδώνει με τη σύνδεση ev-a↔ev-b
 * και το stage-2 με την ev-c↔ev-d, άρα δύο ταυτόχρονες συνδέσεις γράφουν και οι δύο τη session.
 */
@Import(JournalConcurrencyIntegrationTest.ConcurrencyMissionConfig.class)
class JournalConcurrencyIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "journal-concurrency-mission";

    static MissionDefinition definition() {
        return new MissionDefinition(
                MISSION, "Journal concurrency", "Μόνο για tests",
                Set.of(new Evidence("ev-a", "A", false, "local", null, "a"),
                        new Evidence("ev-b", "B", false, "local", null, "b"),
                        new Evidence("ev-c", "C", false, "local", null, "c"),
                        new Evidence("ev-d", "D", false, "local", null, "d")),
                Set.of(new Stage("stage-start", "Start", Set.of("stage-1", "stage-2"), Set.of("p-open")),
                        new Stage("stage-1", "One", Set.of(), Set.of("p-1")),
                        new Stage("stage-2", "Two", Set.of(), Set.of("p-2"))),
                Set.of(new Puzzle("p-open", "Open", "1816", "text", Set.of()),
                        new Puzzle("p-1", "One", "one", "text", Set.of()),
                        new Puzzle("p-2", "Two", "two", "text", Set.of())),
                Set.<Rule>of(new RequiresAll("unlock-1", "stage-1", Set.of("ev-a", "ev-b")),
                        new RequiresAll("unlock-2", "stage-2", Set.of("ev-c", "ev-d"))),
                Set.of("stage-start"),
                Set.of());
    }

    @TestConfiguration
    static class ConcurrencyMissionConfig {
        @Bean
        @Primary
        MissionDefinitionProvider journalConcurrencyDefinitionProvider() {
            return id -> MISSION.equals(id) ? Optional.of(definition()) : Optional.empty();
        }
    }

    @Autowired MissionSessionRepository sessions;
    @Autowired JdbcTemplate jdbc;

    MockHttpSession alice;
    MockHttpSession bob;
    long sessionId;

    @BeforeEach
    void setUpTeamAndSession() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        registerUser("bob@example.com", "bob", "password123");
        alice = login("alice@example.com", "password123");
        bob = login("bob@example.com", "password123");

        String team = createTeam(alice, "Alpha Team");
        Number teamId = field(team, "$.id");
        joinTeam(bob, field(team, "$.inviteCode"));

        MissionSession session = new MissionSession();
        session.setTeamId(teamId.longValue());
        session.setMissionId(MISSION);
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.setStartedBy(jdbc.queryForObject("select id from users where username = 'alice'", Long.class));
        session.updateProgress(new MissionState(
                Set.of("ev-a", "ev-b", "ev-c", "ev-d"), Set.of("stage-start"), Set.of(), Status.ACTIVE));
        sessionId = sessions.saveAndFlush(session).getId();
    }

    // ---------- βοηθητικά ----------

    private Callable<MvcResult> addEntry(MockHttpSession who, String evidenceId) {
        return () -> mvc.perform(post("/api/sessions/{id}/journal", sessionId).session(who)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"evidenceId\":\"" + evidenceId + "\"}")).andReturn();
    }

    private Callable<MvcResult> addLink(MockHttpSession who, String first, String second) {
        return () -> mvc.perform(post("/api/sessions/{id}/journal/links", sessionId).session(who)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstEvidenceId\":\"" + first + "\",\"secondEvidenceId\":\"" + second + "\"}"))
                .andReturn();
    }

    private void journal(String... evidenceIds) throws Exception {
        for (String id : evidenceIds) {
            assertThat(addEntry(alice, id).call().getResponse().getStatus()).isEqualTo(201);
        }
    }

    /** Εκτελεί τις δύο ενέργειες ταυτόχρονα: και τα δύο threads ξεκινούν μαζί με CountDownLatch. */
    private List<MvcResult> inParallel(Callable<MvcResult> first, Callable<MvcResult> second) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<MvcResult> a = pool.submit(() -> {
                ready.countDown();
                start.await(10, TimeUnit.SECONDS);
                return first.call();
            });
            Future<MvcResult> b = pool.submit(() -> {
                ready.countDown();
                start.await(10, TimeUnit.SECONDS);
                return second.call();
            });
            ready.await(10, TimeUnit.SECONDS);
            start.countDown();
            return List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    private static List<Integer> sortedStatuses(List<MvcResult> results) {
        return results.stream().map(r -> r.getResponse().getStatus()).sorted().toList();
    }

    private static String errorCodeOf(List<MvcResult> results, int status) throws Exception {
        MvcResult failed = results.stream().filter(r -> r.getResponse().getStatus() == status).findFirst().orElseThrow();
        String body = failed.getResponse().getContentAsString();
        String code = com.jayway.jsonpath.JsonPath.read(body, "$.code");
        return code;
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table + " where session_id = ?", Integer.class, sessionId);
    }

    private boolean stageUnlockedInDb(String stageId) {
        Boolean unlocked = jdbc.queryForObject(
                "select ? = ANY(unlocked_stage_ids) from mission_sessions where id = ?",
                Boolean.class, stageId, sessionId);
        return Boolean.TRUE.equals(unlocked);
    }

    // ---------- tests ----------

    @Test
    void sameEvidenceAddedSimultaneously_oneWins_theOtherGets409_andNoDuplicate() throws Exception {
        List<MvcResult> results = inParallel(addEntry(alice, "ev-a"), addEntry(bob, "ev-a"));

        assertThat(sortedStatuses(results)).containsExactly(201, 409);
        assertThat(errorCodeOf(results, 409)).isEqualTo("EVIDENCE_ALREADY_IN_JOURNAL");
        assertThat(count("journal_entries")).isEqualTo(1);
    }

    @RepeatedTest(20)
    void differentEvidenceAddedSimultaneously_bothAreSaved() throws Exception {
        List<MvcResult> results = inParallel(addEntry(alice, "ev-a"), addEntry(bob, "ev-b"));

        assertThat(sortedStatuses(results)).containsExactly(201, 201);
        assertThat(count("journal_entries")).isEqualTo(2);
    }

    @Test
    void sameLinkInOppositeOrderSimultaneously_oneWins_theOtherGets409() throws Exception {
        journal("ev-a", "ev-b");

        List<MvcResult> results = inParallel(addLink(alice, "ev-a", "ev-b"), addLink(bob, "ev-b", "ev-a"));

        assertThat(sortedStatuses(results)).containsExactly(201, 409);
        assertThat(errorCodeOf(results, 409)).isEqualTo("EVIDENCE_ALREADY_LINKED");
        assertThat(count("evidence_links")).isEqualTo(1);
    }

    /** Και οι δύο συνδέσεις γράφουν τη session (@Version): χωρίς retry η μία θα έπαιρνε 409 και θα χανόταν. */
    @RepeatedTest(5)
    void linksUnlockingDifferentStagesSimultaneously_neitherIsLost() throws Exception {
        journal("ev-a", "ev-b", "ev-c", "ev-d");

        List<MvcResult> results = inParallel(addLink(alice, "ev-a", "ev-b"), addLink(bob, "ev-c", "ev-d"));

        assertThat(sortedStatuses(results)).containsExactly(201, 201);
        assertThat(count("evidence_links")).isEqualTo(2);
        assertThat(stageUnlockedInDb("stage-1")).isTrue();
        assertThat(stageUnlockedInDb("stage-2")).isTrue();
    }
}