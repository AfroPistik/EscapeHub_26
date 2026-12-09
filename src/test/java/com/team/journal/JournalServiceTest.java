package com.team.journal;

import com.team.journal.api.JournalEntryView;
import com.team.mission.api.MissionState;
import com.team.mission.api.SessionStateReader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JournalServiceImplTest {

    private static final long SESSION_ID = 1L;
    private static final long USER_ID = 42L;

    private JournalEntryRepository repository;
    private SessionStateReader stateReader;
    private JournalServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(JournalEntryRepository.class);
        stateReader = mock(SessionStateReader.class);
        service = new JournalServiceImpl(repository, stateReader);

        // Μπορεί να αντικατασταθεί από τον test builder του Μέλους 4 (E3-S1).
        when(stateReader.stateOf(SESSION_ID)).thenReturn(
                new MissionState(Set.of("ev-101"), Set.of(), Set.of(), null));
    }

    @Test
    void addsRevealedEvidence() {
        when(repository.existsBySessionIdAndEvidenceId(SESSION_ID, "ev-101")).thenReturn(false);
        when(repository.saveAndFlush(any(JournalEntry.class))).thenAnswer(inv -> {
            JournalEntry e = inv.getArgument(0);
            ReflectionTestUtils.setField(e, "id", 7L);
            ReflectionTestUtils.setField(e, "createdAt", Instant.parse("2026-12-01T10:00:00Z"));
            return e;
        });

        JournalEntryView view = service.addEntry(SESSION_ID, "ev-101", USER_ID);

        ArgumentCaptor<JournalEntry> captor = ArgumentCaptor.forClass(JournalEntry.class);
        verify(repository).saveAndFlush(captor.capture());
        assertEquals(SESSION_ID, captor.getValue().getSessionId());
        assertEquals("ev-101", captor.getValue().getEvidenceId());
        assertEquals(USER_ID, captor.getValue().getAddedBy());
        assertEquals(7L, view.id());
        assertEquals(USER_ID, view.addedByUserId());
    }

    @Test
    void rejectsNotRevealedEvidenceAndSavesNothing() {
        assertThrows(ForbiddenEvidenceException.class,
                () -> service.addEntry(SESSION_ID, "ev-locked", USER_ID));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsDuplicateEvidence() {
        when(repository.existsBySessionIdAndEvidenceId(SESSION_ID, "ev-101")).thenReturn(true);

        assertThrows(DuplicateJournalEntryException.class,
                () -> service.addEntry(SESSION_ID, "ev-101", USER_ID));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void mapsConcurrentDuplicateToConflict() {
        when(repository.existsBySessionIdAndEvidenceId(SESSION_ID, "ev-101")).thenReturn(false);
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq"));

        assertThrows(DuplicateJournalEntryException.class,
                () -> service.addEntry(SESSION_ID, "ev-101", USER_ID));
    }

    @Test
    void listsEntriesInRepositoryOrder() {
        JournalEntry first = new JournalEntry(SESSION_ID, "ev-101", USER_ID);
        JournalEntry second = new JournalEntry(SESSION_ID, "ev-102", 43L);
        ReflectionTestUtils.setField(first, "id", 1L);
        ReflectionTestUtils.setField(second, "id", 2L);
        ReflectionTestUtils.setField(first, "createdAt", Instant.parse("2026-12-01T10:00:00Z"));
        ReflectionTestUtils.setField(second, "createdAt", Instant.parse("2026-12-01T10:05:00Z"));
        when(repository.findBySessionIdOrderByCreatedAtAscIdAsc(SESSION_ID))
                .thenReturn(List.of(first, second));

        List<JournalEntryView> result = service.listEntries(SESSION_ID);

        assertEquals(2, result.size());
        assertEquals("ev-101", result.get(0).evidenceId());
        assertEquals("ev-102", result.get(1).evidenceId());
    }
}