package com.team.journal.internal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JournalEntryRepositoryTest {

    private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

    @Autowired JournalEntryRepository repository;

    @Test
    void findBySession_ordersByCreatedAtThenId_andShowsEntriesOfAllMembers() {
        // Αποθηκεύονται εσκεμμένα με ανάποδη σειρά χρόνου.
        repository.save(new JournalEntry(1L, "c", 102L, T0.plusSeconds(20)));
        repository.save(new JournalEntry(1L, "a", 100L, T0));
        repository.save(new JournalEntry(1L, "b", 101L, T0.plusSeconds(10)));

        List<JournalEntry> result = repository.findBySessionIdOrderByCreatedAtAscIdAsc(1L);

        assertThat(result).extracting(JournalEntry::getEvidenceId).containsExactly("a", "b", "c");
        assertThat(result).extracting(JournalEntry::getAddedBy).containsExactly(100L, 101L, 102L);
    }

    @Test
    void findBySession_sameTimestamp_fallsBackToIdOrder() {
        repository.save(new JournalEntry(1L, "first", 100L, T0));
        repository.save(new JournalEntry(1L, "second", 101L, T0));

        List<JournalEntry> result = repository.findBySessionIdOrderByCreatedAtAscIdAsc(1L);

        assertThat(result).extracting(JournalEntry::getEvidenceId).containsExactly("first", "second");
    }

    @Test
    void findBySession_doesNotReturnOtherSessionsEntries() {
        repository.save(new JournalEntry(1L, "a", 100L, T0));
        repository.save(new JournalEntry(2L, "x", 200L, T0));

        assertThat(repository.findBySessionIdOrderByCreatedAtAscIdAsc(1L))
                .extracting(JournalEntry::getEvidenceId).containsExactly("a");
    }
}