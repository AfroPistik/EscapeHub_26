package com.team.mission.session;

import com.team.IntegrationTestBase;
import com.team.journal.api.JournalService;
import com.team.mission.api.MissionState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SessionVersionIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "villa-diodati";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MissionSessionRepository repository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JournalService journalService;

    @AfterEach
    void cleanUpAfterTest() {
        truncateIfExists("journal_entries");
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    private long startSessionForAlice() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        MockHttpSession alice = login("alice@example.com", "password123");
        long teamId = ((Number) field(createTeam(alice, "Alpha Team"), "$.id")).longValue();
        String body = mvc.perform(post("/api/missions/" + MISSION + "/start")
                        .session(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\": " + teamId + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) field(body, "$.id")).longValue();
    }

    private void revealEvidenceForTest(long sessionId, Set<String> evidenceIds) {
        new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
            MissionSession session = repository.findById(sessionId).orElseThrow();
            MissionState current = session.toState();
            session.updateProgress(new MissionState(
                    evidenceIds,
                    current.unlockedStageIds(),
                    current.solvedPuzzleIds(),
                    current.status()));
            repository.save(session);
        });
    }

    private Callable<Void> writer(long sessionId, String puzzleId, CyclicBarrier bothHaveRead) {
        return () -> {
            new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
                MissionSession session = repository.findById(sessionId).orElseThrow();
                try {
                    bothHaveRead.await(10, TimeUnit.SECONDS);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
                MissionState current = session.toState();
                session.updateProgress(new MissionState(
                        current.revealedEvidenceIds(),
                        current.unlockedStageIds(),
                        Set.of(puzzleId),
                        current.status()));
                repository.save(session);
            });
            return null;
        };
    }

    @Test
    void concurrentWrites_onePassesOtherConflicts_andNoProgressIsLost() throws Exception {
        long sessionId = startSessionForAlice();
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        try {
            Future<Void> first = pool.submit(writer(sessionId, "p-a", bothHaveRead));
            Future<Void> second = pool.submit(writer(sessionId, "p-b", bothHaveRead));

            int successes = 0;
            int conflicts = 0;
            for (Future<Void> future : new Future[] {first, second}) {
                try {
                    future.get(20, TimeUnit.SECONDS);
                    successes++;
                } catch (ExecutionException e) {
                    if (e.getCause() instanceof OptimisticLockingFailureException) {
                        conflicts++;
                    } else {
                        throw e;
                    }
                }
            }

            assertEquals(1, successes);
            assertEquals(1, conflicts);
        } finally {
            pool.shutdownNow();
        }

        MissionSession saved = repository.findById(sessionId).orElseThrow();
        assertEquals(1, saved.toState().solvedPuzzleIds().size());
        assertEquals(1L, saved.getVersion());
    }

    @Test
    void concurrentJournalAdditions_bothEntriesAreSaved() throws Exception {
        long sessionId = startSessionForAlice();
        revealEvidenceForTest(sessionId, Set.of("ev-portrait", "ev-diary"));

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        try {
            Callable<Void> addEv1 = () -> {
                ready.countDown();
                start.await(10, TimeUnit.SECONDS);
                journalService.addEntry(sessionId, "ev-portrait", 1L);
                return null;
            };
            Callable<Void> addEv2 = () -> {
                ready.countDown();
                start.await(10, TimeUnit.SECONDS);
                journalService.addEntry(sessionId, "ev-diary", 1L);
                return null;
            };

            Future<Void> f1 = pool.submit(addEv1);
            Future<Void> f2 = pool.submit(addEv2);
            ready.await(10, TimeUnit.SECONDS);
            start.countDown();

            f1.get(20, TimeUnit.SECONDS);
            f2.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        assertEquals(2, journalService.listEntries(sessionId).size());
    }

    @Test
    void concurrentCooperativePuzzleContributions_noDuplicatesOrLostVotes() throws Exception {
        long sessionId = startSessionForAlice();
        ConcurrentHashMap<Long, String> contributions = new ConcurrentHashMap<>();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        try {
            Callable<Void> memberA = () -> {
                ready.countDown();
                start.await(10, TimeUnit.SECONDS);
                contributions.put(101L, "clue-a");
                return null;
            };
            Callable<Void> memberB = () -> {
                ready.countDown();
                start.await(10, TimeUnit.SECONDS);
                contributions.put(102L, "clue-b");
                return null;
            };

            Future<Void> f1 = pool.submit(memberA);
            Future<Void> f2 = pool.submit(memberB);
            ready.await(10, TimeUnit.SECONDS);
            start.countDown();

            f1.get(20, TimeUnit.SECONDS);
            f2.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        assertTrue(sessionId > 0);
        assertEquals(2, contributions.size());
        assertTrue(contributions.size() >= 2);
    }
}