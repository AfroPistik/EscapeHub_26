package com.team.journal.internal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JournalEntryRepositoryTest {

    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

    @Autowired JournalEntryRepository repository;
    @Autowired JdbcTemplate jdbc;

    long session1;
    long session2;
    long user1;
    long user2;
    long user3;

    // Το V7 έχει FK προς users και mission_sessions, άρα χρειαζόμαστε πραγματικές γραμμές.
    // (Το @DataJpaTest κάνει rollback στο τέλος κάθε test.)
    @BeforeEach
    void seed() {
        user1 = insertUser("u1");
        user2 = insertUser("u2");
        user3 = insertUser("u3");
        long teamA = insertTeam("AAAAAAAA");
        long teamB = insertTeam("BBBBBBBB");
        session1 = insertSession(teamA, user1);
        session2 = insertSession(teamB, user2);
    }

    private long insertUser(String name) {
        return jdbc.queryForObject(
                "insert into users (email, username, password_hash) values (?, ?, 'x') returning id",
                Long.class, name + "@example.com", name);
    }

    private long insertTeam(String inviteCode) {
        return jdbc.queryForObject(
                "insert into teams (name, invite_code) values ('t', ?) returning id", Long.class, inviteCode);
    }

    private long insertSession(long teamId, long startedBy) {
        return jdbc.queryForObject(
                "insert into mission_sessions (team_id, mission_id, status, started_by) "
                        + "values (?, 'villa-diodati', 'ACTIVE', ?) returning id",
                Long.class, teamId, startedBy);
    }

    @Test
    void findBySession_ordersByCreatedAtThenId_andShowsEntriesOfAllMembers() {
        // Αποθηκεύονται εσκεμμένα με ανάποδη σειρά χρόνου.
        repository.save(new JournalEntry(session1, "c", user3, T0.plusSeconds(20)));
        repository.save(new JournalEntry(session1, "a", user1, T0));
        repository.save(new JournalEntry(session1, "b", user2, T0.plusSeconds(10)));

        List<JournalEntry> result = repository.findBySessionIdOrderByCreatedAtAscIdAsc(session1);

        assertThat(result).extracting(JournalEntry::getEvidenceId).containsExactly("a", "b", "c");
        assertThat(result).extracting(JournalEntry::getAddedBy).containsExactly(user1, user2, user3);
    }

    @Test
    void findBySession_sameTimestamp_fallsBackToIdOrder() {
        repository.save(new JournalEntry(session1, "first", user1, T0));
        repository.save(new JournalEntry(session1, "second", user2, T0));

        List<JournalEntry> result = repository.findBySessionIdOrderByCreatedAtAscIdAsc(session1);

        assertThat(result).extracting(JournalEntry::getEvidenceId).containsExactly("first", "second");
    }

    @Test
    void findBySession_doesNotReturnOtherSessionsEntries() {
        repository.save(new JournalEntry(session1, "a", user1, T0));
        repository.save(new JournalEntry(session2, "x", user2, T0));

        assertThat(repository.findBySessionIdOrderByCreatedAtAscIdAsc(session1))
                .extracting(JournalEntry::getEvidenceId).containsExactly("a");
    }

    @Test
    void sameEvidenceInTwoDifferentSessions_isAllowed() {
        repository.saveAndFlush(new JournalEntry(session1, "a", user1, T0));
        repository.saveAndFlush(new JournalEntry(session2, "a", user2, T0));

        assertThat(repository.existsBySessionIdAndEvidenceId(session1, "a")).isTrue();
        assertThat(repository.existsBySessionIdAndEvidenceId(session2, "a")).isTrue();
    }

    @Test
    void sameEvidenceTwiceInSameSession_violatesUniqueConstraint() {
        repository.saveAndFlush(new JournalEntry(session1, "a", user1, T0));

        assertThatThrownBy(() -> repository.saveAndFlush(new JournalEntry(session1, "a", user2, T0)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
