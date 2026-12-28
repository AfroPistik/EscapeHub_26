package com.team.team;

import com.team.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests ορίων στα πεδία εισόδου χρηστών και ομάδων (#254).
 *
 * Για κάθε όριο: τιμή ακριβώς στο όριο -> επιτυχία, ένας χαρακτήρας έξω -> 400.
 * Κενό / απόν πεδίο και λάθος μορφή email -> 400.
 * Σε κάθε 400 ελέγχεται στη βάση ότι δεν δημιουργήθηκε χρήστης, ομάδα ή μέλος.
 *
 * Endpoints: POST /api/auth/register, POST /api/auth/login,
 * POST /api/teams, POST /api/teams/join.
 */
class InputBoundaryIntegrationTest extends IntegrationTestBase {

    private static final String PASSWORD = "password123";
    private static final String VALID_EMAIL = "ok@example.com";
    private static final String VALID_USERNAME = "validuser";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanUpAfterTest() {
        jdbcTemplate.execute("TRUNCATE team_members, teams, users RESTART IDENTITY CASCADE");
    }

    // ---------- βοηθητικά ----------

    /** Φτιάχνει JSON από ζεύγη όνομα/τιμή. Τιμή null = το πεδίο λείπει εντελώς από το σώμα. */
    private static String json(String... keyValues) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < keyValues.length; i += 2) {
            if (keyValues[i + 1] == null) {
                continue;
            }
            if (sb.length() > 1) {
                sb.append(',');
            }
            sb.append('"').append(keyValues[i]).append("\":\"").append(keyValues[i + 1]).append('"');
        }
        return sb.append('}').toString();
    }

    /**
     * Έγκυρο email με ακριβώς {@code total} χαρακτήρες.
     * Τοπικό μέρος 40 χαρακτήρων, domain με labels έως 63 χαρακτήρων και κατάληξη ".com".
     */
    private static String emailOfLength(int total) {
        String local = "a".repeat(40);
        int labelChars = total - local.length() - 1 - ".com".length();
        StringBuilder domain = new StringBuilder();
        while (labelChars > 63) {
            domain.append("b".repeat(63)).append('.');
            labelChars -= 64;
        }
        domain.append("b".repeat(labelChars));
        String email = local + "@" + domain + ".com";
        assertEquals(total, email.length(), "ο βοηθητικός κώδικας έφτιαξε λάθος μήκος email");
        return email;
    }

    private MockHttpServletRequestBuilder jsonPost(String path, String body) {
        return post(path).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private void expectValidationError(String path, String body, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder request = jsonPost(path, body);
        if (session != null) {
            request.session(session);
        }
        mvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private int userCount() {
        Integer count = jdbcTemplate.queryForObject("select count(*) from users", Integer.class);
        return count == null ? 0 : count;
    }

    private int teamCount() {
        Integer count = jdbcTemplate.queryForObject("select count(*) from teams", Integer.class);
        return count == null ? 0 : count;
    }

    private int memberCount() {
        Integer count = jdbcTemplate.queryForObject("select count(*) from team_members", Integer.class);
        return count == null ? 0 : count;
    }

    // ---------- εγγραφή: POST /api/auth/register ----------

    static Stream<Arguments> validRegistrations() {
        return Stream.of(
                Arguments.of("username 3 χαρακτήρες (κάτω όριο)", VALID_EMAIL, "abc", PASSWORD),
                Arguments.of("username 30 χαρακτήρες (πάνω όριο)", VALID_EMAIL, "u".repeat(30), PASSWORD),
                Arguments.of("password 8 χαρακτήρες (κάτω όριο)", VALID_EMAIL, VALID_USERNAME, "p".repeat(8)),
                Arguments.of("password 72 χαρακτήρες (πάνω όριο)", VALID_EMAIL, VALID_USERNAME, "p".repeat(72)),
                Arguments.of("email 255 χαρακτήρες (πάνω όριο)", emailOfLength(255), VALID_USERNAME, PASSWORD));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("validRegistrations")
    void register_atBoundary_isAccepted(String label, String email, String username, String password)
            throws Exception {
        mvc.perform(jsonPost("/api/auth/register", json("email", email, "username", username, "password", password)))
                .andExpect(status().is2xxSuccessful());

        assertEquals(1, userCount(), "ο χρήστης πρέπει να αποθηκευτεί");
    }

    static Stream<Arguments> invalidRegistrations() {
        return Stream.of(
                // username
                Arguments.of("username 2 χαρακτήρες", VALID_EMAIL, "ab", PASSWORD),
                Arguments.of("username 31 χαρακτήρες", VALID_EMAIL, "u".repeat(31), PASSWORD),
                Arguments.of("username κενό", VALID_EMAIL, "", PASSWORD),
                Arguments.of("username μόνο κενά", VALID_EMAIL, "   ", PASSWORD),
                Arguments.of("username απόν", VALID_EMAIL, null, PASSWORD),
                // password
                Arguments.of("password 7 χαρακτήρες", VALID_EMAIL, VALID_USERNAME, "p".repeat(7)),
                Arguments.of("password 73 χαρακτήρες", VALID_EMAIL, VALID_USERNAME, "p".repeat(73)),
                Arguments.of("password κενό", VALID_EMAIL, VALID_USERNAME, ""),
                Arguments.of("password μόνο κενά", VALID_EMAIL, VALID_USERNAME, "        "),
                Arguments.of("password απόν", VALID_EMAIL, VALID_USERNAME, null),
                // email
                Arguments.of("email 256 χαρακτήρες", emailOfLength(256), VALID_USERNAME, PASSWORD),
                Arguments.of("email κενό", "", VALID_USERNAME, PASSWORD),
                Arguments.of("email μόνο κενά", "   ", VALID_USERNAME, PASSWORD),
                Arguments.of("email απόν", null, VALID_USERNAME, PASSWORD),
                Arguments.of("email χωρίς @", "not-an-email", VALID_USERNAME, PASSWORD),
                Arguments.of("email χωρίς domain", "user@", VALID_USERNAME, PASSWORD),
                Arguments.of("email χωρίς τοπικό μέρος", "@example.com", VALID_USERNAME, PASSWORD),
                // όλα απόντα
                Arguments.of("όλα τα πεδία απόντα", null, null, null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRegistrations")
    void register_withInvalidInput_returns400_andCreatesNoUser(String label, String email, String username,
                                                               String password) throws Exception {
        expectValidationError("/api/auth/register",
                json("email", email, "username", username, "password", password), null);

        assertEquals(0, userCount(), "δεν πρέπει να δημιουργηθεί χρήστης");
    }

    // ---------- login: POST /api/auth/login ----------

    static Stream<Arguments> invalidLogins() {
        return Stream.of(
                Arguments.of("email κενό", "", PASSWORD),
                Arguments.of("email μόνο κενά", "   ", PASSWORD),
                Arguments.of("email απόν", null, PASSWORD),
                Arguments.of("password κενό", VALID_EMAIL, ""),
                Arguments.of("password μόνο κενά", VALID_EMAIL, "   "),
                Arguments.of("password απόν", VALID_EMAIL, null),
                Arguments.of("και τα δύο πεδία απόντα", null, null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidLogins")
    void login_withEmptyOrMissingFields_returns400_andChangesNothing(String label, String email, String password)
            throws Exception {
        registerUser(VALID_EMAIL, VALID_USERNAME, PASSWORD);
        int usersBefore = userCount();

        expectValidationError("/api/auth/login", json("email", email, "password", password), null);

        assertEquals(usersBefore, userCount(), "το login δεν πρέπει να αλλάζει τους χρήστες");
        assertEquals(0, teamCount());
        assertEquals(0, memberCount());
    }

    // ---------- δημιουργία ομάδας: POST /api/teams ----------

    static Stream<Arguments> validTeamNames() {
        return Stream.of(
                Arguments.of("όνομα ομάδας 3 χαρακτήρες (κάτω όριο)", "abc"),
                Arguments.of("όνομα ομάδας 50 χαρακτήρες (πάνω όριο)", "t".repeat(50)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("validTeamNames")
    void createTeam_atBoundary_isAccepted(String label, String name) throws Exception {
        registerUser(VALID_EMAIL, VALID_USERNAME, PASSWORD);
        MockHttpSession session = login(VALID_EMAIL, PASSWORD);

        mvc.perform(jsonPost("/api/teams", json("name", name)).session(session))
                .andExpect(status().is2xxSuccessful());

        assertEquals(1, teamCount(), "η ομάδα πρέπει να αποθηκευτεί");
        assertEquals(1, memberCount(), "ο δημιουργός πρέπει να γίνει μέλος");
    }

    static Stream<Arguments> invalidTeamNames() {
        return Stream.of(
                Arguments.of("όνομα ομάδας 2 χαρακτήρες", "ab"),
                Arguments.of("όνομα ομάδας 51 χαρακτήρες", "t".repeat(51)),
                Arguments.of("όνομα ομάδας κενό", ""),
                Arguments.of("όνομα ομάδας μόνο κενά", "     "),
                Arguments.of("όνομα ομάδας απόν", null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTeamNames")
    void createTeam_withInvalidName_returns400_andCreatesNoTeam(String label, String name) throws Exception {
        registerUser(VALID_EMAIL, VALID_USERNAME, PASSWORD);
        MockHttpSession session = login(VALID_EMAIL, PASSWORD);

        expectValidationError("/api/teams", json("name", name), session);

        assertEquals(0, teamCount(), "δεν πρέπει να δημιουργηθεί ομάδα");
        assertEquals(0, memberCount(), "δεν πρέπει να δημιουργηθεί μέλος");
    }

    // ---------- join: POST /api/teams/join ----------

    static Stream<Arguments> invalidInviteCodes() {
        return Stream.of(
                Arguments.of("κωδικός πρόσκλησης κενός", ""),
                Arguments.of("κωδικός πρόσκλησης μόνο κενά", "   "),
                Arguments.of("κωδικός πρόσκλησης απών", null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidInviteCodes")
    void join_withEmptyOrMissingInviteCode_returns400_andAddsNoMember(String label, String inviteCode)
            throws Exception {
        registerUser("alice@example.com", "alice", PASSWORD);
        registerUser("bob@example.com", "bob", PASSWORD);
        MockHttpSession alice = login("alice@example.com", PASSWORD);
        MockHttpSession bob = login("bob@example.com", PASSWORD);
        createTeam(alice, "Alpha Team");
        int teamsBefore = teamCount();
        int membersBefore = memberCount();

        expectValidationError("/api/teams/join", json("inviteCode", inviteCode), bob);

        assertEquals(teamsBefore, teamCount());
        assertEquals(membersBefore, memberCount(), "δεν πρέπει να προστεθεί μέλος");
    }

    @Test
    void join_withEmptyBody_returns400_andAddsNoMember() throws Exception {
        registerUser("alice@example.com", "alice", PASSWORD);
        registerUser("bob@example.com", "bob", PASSWORD);
        MockHttpSession alice = login("alice@example.com", PASSWORD);
        MockHttpSession bob = login("bob@example.com", PASSWORD);
        createTeam(alice, "Alpha Team");
        int membersBefore = memberCount();

        expectValidationError("/api/teams/join", "{}", bob);

        assertEquals(membersBefore, memberCount(), "δεν πρέπει να προστεθεί μέλος");
    }
}
