package com.team.journal.internal;

import com.team.journal.api.EvidenceNotRevealedException;
import com.team.journal.api.JournalEntryView;
import com.team.mission.api.MissionState;
import com.team.mission.api.SessionStateReader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import com.team.mission.model.Status;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import org.springframework.dao.DataIntegrityViolationException;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
@ExtendWith(MockitoExtension.class)
class JournalServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final long SESSION = 7L;
    private static final long USER = 100L;

    @Mock JournalEntryRepository repository;
    @Mock SessionStateReader stateReader;

    JournalServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new JournalServiceImpl(repository, stateReader, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private MissionState stateWithRevealed(String... evidenceIds) {
        return new MissionState(Set.of(evidenceIds), Set.of("stage-1"), Set.of(),
                Status.ACTIVE);
    }

    @Test
    void addEntry_revealedEvidence_isSavedAndReturned() {
        when(stateReader.stateOf(SESSION)).thenReturn(stateWithRevealed("letter-shelley"));
        when(repository.saveAndFlush(any(JournalEntry.class))).thenAnswer(inv -> {
            JournalEntry e = inv.getArgument(0);
            ReflectionTestUtils.setField(e, "id", 42L);
            return e;
        });

        JournalEntryView view = service.addEntry(SESSION, "letter-shelley", USER);

        assertThat(view.id()).isEqualTo(42L);
        assertThat(view.sessionId()).isEqualTo(SESSION);
        assertThat(view.evidenceId()).isEqualTo("letter-shelley");
        assertThat(view.addedByUserId()).isEqualTo(USER);
        assertThat(view.createdAt()).isEqualTo(NOW);
    }

    @Test
    void addEntry_unrevealedEvidence_isRejectedAndNothingIsSaved() {
        when(stateReader.stateOf(SESSION)).thenReturn(stateWithRevealed("letter-shelley"));

        assertThatThrownBy(() -> service.addEntry(SESSION, "secret-diary", USER))
                .isInstanceOf(EvidenceNotRevealedException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addEntry_emptyRevealedSet_isRejected() {
        when(stateReader.stateOf(SESSION)).thenReturn(stateWithRevealed());

        assertThatThrownBy(() -> service.addEntry(SESSION, "letter-shelley", USER))
                .isInstanceOf(EvidenceNotRevealedException.class);

        verify(repository, never()).save(any());
    }
    @Test
    void addEntry_evidenceIdWithSpaces_isTrimmedBeforeCheckAndSave() {
        when(stateReader.stateOf(SESSION)).thenReturn(stateWithRevealed("letter-shelley"));
        when(repository.saveAndFlush(any(JournalEntry.class))).thenAnswer(inv -> {
            JournalEntry e = inv.getArgument(0);
            ReflectionTestUtils.setField(e, "id", 42L);
            return e;
        });

        JournalEntryView view = service.addEntry(SESSION, "  letter-shelley ", USER);

        assertThat(view.evidenceId()).isEqualTo("letter-shelley");
    }

    @Test
    void addEntry_completedMission_isRejectedWithConflict() {
        when(stateReader.stateOf(SESSION)).thenReturn(new MissionState(
                Set.of("letter-shelley"), Set.of(), Set.of(), Status.COMPLETED));

        assertThatThrownBy(() -> service.addEntry(SESSION, "letter-shelley", USER))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.SESSION_NOT_ACTIVE));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void addEntry_alreadyInJournal_isRejectedWithConflict() {
        when(stateReader.stateOf(SESSION)).thenReturn(stateWithRevealed("letter-shelley"));
        when(repository.existsBySessionIdAndEvidenceId(SESSION, "letter-shelley")).thenReturn(true);

        assertThatThrownBy(() -> service.addEntry(SESSION, "letter-shelley", USER))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.EVIDENCE_ALREADY_IN_JOURNAL));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void addEntry_concurrentDuplicate_uniqueViolationBecomesConflict() {
        when(stateReader.stateOf(SESSION)).thenReturn(stateWithRevealed("letter-shelley"));
        when(repository.existsBySessionIdAndEvidenceId(anyLong(), anyString())).thenReturn(false);
        when(repository.saveAndFlush(any(JournalEntry.class)))
                .thenThrow(new DataIntegrityViolationException("uq_journal_entries_session_evidence"));

        assertThatThrownBy(() -> service.addEntry(SESSION, "letter-shelley", USER))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.EVIDENCE_ALREADY_IN_JOURNAL));
    }
}