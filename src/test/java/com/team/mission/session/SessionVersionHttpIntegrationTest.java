package com.team.mission.session;

import com.jayway.jsonpath.JsonPath;
import com.team.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Σύγκρουση εκδόσεων (@Version) μέσα από HTTP: δύο παίκτες απαντούν ταυτόχρονα σε διαφορετικούς
 * γρίφους της ίδιας session. Και οι δύο διαβάζουν την ίδια έκδοση. Η μία απάντηση αποθηκεύεται (200),
 * η άλλη φτάνει στον client ως 409 CONFLICT, όχι ως 500.
 * Το barrier στο requireActive() εξασφαλίζει ότι και οι δύο έχουν διαβάσει πριν γράψει κάποιος.
 */
class SessionVersionHttpIntegrationTest extends IntegrationTestBase {

    private static final String MISSION = "villa-diodati";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private MissionSessionCompletionService completionService;

    private MockHttpSession alice;

    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    private String startSession() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        alice = login("alice@example.com", "password123");
        Number teamId = field(createTeam(alice, "Alpha Team"), "$.id");
        String response = mvc.perform(post("/api/missions/" + MISSION + "/start").session(alice)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamId\": " + teamId + "}"))
                .andReturn().getResponse().getContentAsString();
        Number sessionId = field(response, "$.id");
        return "/api/sessions/" + sessionId;
    }

    private Callable<MockHttpServletResponse> answerTask(String url, String puzzleId, String value) {
        return () -> mvc.perform(post(url + "/answers").session(alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"puzzleId\": \"" + puzzleId + "\", \"answer\": \"" + value + "\"}"))
                .andReturn().getResponse();
    }

    @Test
    void concurrentAnswersOnTheSameSession_oneSucceedsAndTheOtherGets409Conflict() throws Exception {
        String url = startSession();

        CyclicBarrier barrier = new CyclicBarrier(2);
        AtomicBoolean armed = new AtomicBoolean(true);
        Mockito.doAnswer(invocation -> {
            Object session = invocation.callRealMethod();
            if (armed.get()) {
                barrier.await(10, TimeUnit.SECONDS);
            }
            return session;
        }).when(completionService).requireActive(anyLong());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<MockHttpServletResponse> responses = new ArrayList<>();
        try {
            Future<MockHttpServletResponse> first = pool.submit(answerTask(url, "portrait-identify", "Mary Shelley"));
            Future<MockHttpServletResponse> second = pool.submit(answerTask(url, "book-prometheus", "Mary Shelley 1818"));
            responses.add(first.get(30, TimeUnit.SECONDS));
            responses.add(second.get(30, TimeUnit.SECONDS));
        } finally {
            armed.set(false);
            pool.shutdownNow();
        }

        List<Integer> statuses = responses.stream().map(MockHttpServletResponse::getStatus).sorted().toList();
        assertEquals(List.of(200, 409), statuses);

        MockHttpServletResponse conflict = responses.stream()
                .filter(r -> r.getStatus() == 409).findFirst().orElseThrow();
        assertEquals("CONFLICT", JsonPath.read(conflict.getContentAsString(), "$.code"));

        Long version = jdbcTemplate.queryForObject("SELECT version FROM mission_sessions", Long.class);
        assertEquals(1L, version);
        assertTrue(statuses.contains(200));
    }
}