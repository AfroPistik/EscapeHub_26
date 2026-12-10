package com.team.journal.internal;

import com.team.journal.api.JournalEntryView;
import com.team.mission.api.SessionStateReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JournalServiceListTest {

    @Mock JournalEntryRepository repository;
    @Mock SessionStateReader stateReader;

    @Test
    void listEntries_mapsEntriesKeepingRepositoryOrder() {
        JournalServiceImpl service = new JournalServiceImpl(
                repository, stateReader, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        JournalEntry first = entry(1L, "a", 100L, "2026-12-01T10:00:00Z");
        JournalEntry second = entry(2L, "b", 101L, "2026-12-01T10:05:00Z");
        when(repository.findBySessionIdOrderByCreatedAtAscIdAsc(7L)).thenReturn(List.of(first, second));

        List<JournalEntryView> result = service.listEntries(7L);

        assertThat(result).extracting(JournalEntryView::id).containsExactly(1L, 2L);
        assertThat(result).extracting(JournalEntryView::evidenceId).containsExactly("a", "b");
    }

    @Test
    void listEntries_emptyJournal_returnsEmptyList() {
        JournalServiceImpl service = new JournalServiceImpl(
                repository, stateReader, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        when(repository.findBySessionIdOrderByCreatedAtAscIdAsc(7L)).thenReturn(List.of());

        assertThat(service.listEntries(7L)).isEmpty();
    }

    private static JournalEntry entry(long id, String evidenceId, long userId, String at) {
        JournalEntry e = new JournalEntry(7L, evidenceId, userId, Instant.parse(at));
        ReflectionTestUtils.setField(e, "id", id);
        return e;
    }
}