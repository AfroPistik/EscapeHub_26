
package com.team.mission.session;

import com.team.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.team.mission.session.TestMissionDefinitionConfig.TEST_MISSION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * - Κάθε endpoint κάτω από /api/sessions/** πρέπει να ελέγχει την πρόσβαση μέλους.
 * - Το test στέλνει έγκυρο σώμα σε κάθε POST (το @Valid τρέχει πριν από τον έλεγχο μέλους,
 *   οπότε με άκυρο σώμα θα παίρναμε 400 και όχι 403).
 * - Αν προστεθεί νέο endpoint κάτω από /api/sessions και δεν μπει στη λίστα ENDPOINTS,
 *   αποτυγχάνει το everySessionEndpointIsCoveredByThisTest.
 */
class SessionEndpointsAccessIntegrationTest extends IntegrationTestBase {

    record Endpoint(String method, String path, String body) {
        @Override
        public String toString() {
            return method + " " + path;
        }
    }

    private static final List<Endpoint> ENDPOINTS = List.of(
            new Endpoint("GET", "/api/sessions/{id}", null),
            new Endpoint("POST", "/api/sessions/{id}/answers", "{\"puzzleId\":\"p-open\",\"answer\":\"1816\"}"),
            new Endpoint("POST", "/api/sessions/{id}/inspect", "{\"itemId\":\"ev-b\"}"),
            new Endpoint("POST", "/api/sessions/{id}/combine", "{\"evidenceIds\":[\"ev-a\",\"ev-b\"]}"),
            new Endpoint("GET", "/api/sessions/{id}/routes", null),
            new Endpoint("GET", "/api/sessions/{id}/content", null),
            new Endpoint("GET", "/api/sessions/{id}/lookup", null),
            new Endpoint("GET", "/api/sessions/{id}/lookup/author", null),
            new Endpoint("GET", "/api/sessions/{id}/final-stage", null),
            new Endpoint("GET", "/api/sessions/{id}/final-archive", null),
            new Endpoint("POST", "/api/sessions/{id}/journal", "{\"evidenceId\":\"ev-a\"}"),
            new Endpoint("GET", "/api/sessions/{id}/journal", null),
            new Endpoint("POST", "/api/sessions/{id}/journal/notes",
                    "{\"evidenceId\":null,\"content\":\"σημείωση\"}"),
            new Endpoint("GET", "/api/sessions/{id}/journal/notes", null),
            new Endpoint("POST", "/api/sessions/{id}/journal/links",
                    "{\"firstEvidenceId\":\"ev-a\",\"secondEvidenceId\":\"ev-b\",\"label\":\"σύνδεση\"}"),
            new Endpoint("GET", "/api/sessions/{id}/journal/links", null),
            new Endpoint("GET", "/api/sessions/{id}/collaborative/{puzzleId}", null)
    );

    static Stream<Endpoint> endpoints() {
        return ENDPOINTS.stream();
    }

    @Autowired
    
    private MissionSessionRepository missionSessionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    private MockHttpSession alice;
    private MockHttpSession carol;

    @AfterEach
    
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    /** Η alice έχει ομάδα και session. Η carol είναι μέλος μόνο μιας άλλης ομάδας. */
    private long createSessionOfAlicesTeam() throws Exception {
        registerUser("alice@example.com", "alice", "password123");
        registerUser("carol@example.com", "carol", "password123");
        alice = login("alice@example.com", "password123");
        carol = login("carol@example.com", "password123");

        Number teamId = field(createTeam(alice, "Alpha Team"), "$.id");
        createTeam(carol, "Other Team");
        Long aliceId = jdbcTemplate.queryForObject("select id from users where username = 'alice'", Long.class);

        MissionSession session = new MissionSession();
        session.setTeamId(teamId.longValue());
        session.setMissionId(TEST_MISSION);
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.setStartedBy(aliceId);
        return missionSessionRepository.saveAndFlush(session).getId();
    }

    private MockHttpServletRequestBuilder build(Endpoint endpoint, long sessionId, MockHttpSession httpSession) {
        MockHttpServletRequestBuilder builder = request(
                HttpMethod.valueOf(endpoint.method()),
                endpoint.path()
                        .replace("{id}", String.valueOf(sessionId))
                        .replace("{puzzleId}", "p-collab"));
        if (httpSession != null) {
            builder.session(httpSession);
        }
        if (endpoint.body() != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(endpoint.body());
        }
        return builder;
    }

    @ParameterizedTest
    @MethodSource("endpoints")
    void nonMember_isForbidden(Endpoint endpoint) throws Exception {
        long sessionId = createSessionOfAlicesTeam();

        mvc.perform(build(endpoint, sessionId, carol))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
    }

    @ParameterizedTest
    @MethodSource("endpoints")
    void unknownSession_isNotFound(Endpoint endpoint) throws Exception {
        createSessionOfAlicesTeam();

        mvc.perform(build(endpoint, 999_999L, alice))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @ParameterizedTest
    
    @MethodSource("endpoints")
    void withoutLogin_isUnauthorized(Endpoint endpoint) throws Exception {
        mvc.perform(build(endpoint, 1L, null))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    
    void everySessionEndpointIsCoveredByThisTest() {
        Set<String> registered = new TreeSet<>();
        for (RequestMappingInfo info : handlerMapping.getHandlerMethods().keySet()) {
            var patterns = info.getPathPatternsCondition();
            if (patterns == null) {
                continue;
            }
            for (String pattern : patterns.getPatternValues()) {
                if (!pattern.startsWith("/api/sessions")) {
                    continue;
                }
                Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
                if (methods.isEmpty()) {
                    registered.add("ANY " + pattern);
                }
                for (RequestMethod method : methods) {
                    registered.add(method + " " + pattern);
                }
            }
        }
        Set<String> tested = ENDPOINTS.stream()
                .map(Endpoint::toString)
                .collect(Collectors.toCollection(TreeSet::new));

        assertEquals(tested, registered,
                "Υπάρχει endpoint κάτω από /api/sessions που δεν είναι στη λίστα ENDPOINTS. "
                        + "Πρόσθεσέ το και βεβαιώσου ότι καλεί requireMemberAccess.");
    }
}
