package com.team.journal.internal;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import com.team.common.error.ValidationException;
import com.team.journal.api.EvidenceLinkResult;
import com.team.journal.api.EvidenceNotRevealedException;
import com.team.journal.api.JournalNoteView;
import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;
import com.team.mission.api.SessionStateReader;
import com.team.mission.model.Status;
import com.team.mission.session.MissionProgressService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JournalLinkServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private static final long SESSION = 7L;
    private static final long USER = 100L;

    @Mock JournalNoteRepository notes;
    @Mock EvidenceLinkRepository links;
    @Mock JournalEntryRepository entries;
    @Mock SessionStateReader stateReader;
    @Mock MissionProgressService progressService;

    JournalLinkServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new JournalLinkServiceImpl(notes, links, entries, stateReader, progressService,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static MissionState active(String... revealed) {
        return new MissionState(Set.of(revealed), Set.of("stage-start"), Set.of(), Status.ACTIVE);
    }

    private static MissionState withStatus(Status status, String... revealed) {
        return new MissionState(Set.of(revealed), Set.of("stage-start"), Set.of(), status);
    }

    private void inJournal(String... ids) {
        for (String id : ids) {
            when(entries.existsBySessionIdAndEvidenceId(SESSION, id)).thenReturn(true);
        }
    }

    private void saveLinkAssigningId() {
        when(links.saveAndFlush(any(EvidenceLink.class))).thenAnswer(inv -> {
            EvidenceLink l = inv.getArgument(0);
            ReflectionTestUtils.setField(l, "id", 5L);
            return l;
        });
    }

    private static EvidenceLink link(String a, String b) {
        EvidenceLink l = new EvidenceLink(SESSION, EvidenceLinkGraph.edge(a, b), null, USER, NOW);
        ReflectionTestUtils.setField(l, "id", 1L); // στη βάση το id το δίνει το IDENTITY
        return l;
    }

    // ---------- Σημειώσεις ----------

    @Test
    void addNote_general_isSavedTrimmed() {
        when(stateReader.stateOf(SESSION)).thenReturn(active());
        when(notes.saveAndFlush(any(JournalNote.class))).thenAnswer(inv -> {
            JournalNote n = inv.getArgument(0);
            ReflectionTestUtils.setField(n, "id", 3L);
            return n;
        });

        JournalNoteView view = service.addNote(SESSION, null, "  Γενεύη 1816;  ", USER);

        assertThat(view.id()).isEqualTo(3L);
        assertThat(view.evidenceId()).isNull();
        assertThat(view.content()).isEqualTo("Γενεύη 1816;");
        assertThat(view.authorUserId()).isEqualTo(USER);
        assertThat(view.createdAt()).isEqualTo(NOW);
    }

    @Test
    void addNote_onJournaledEvidence_isSavedWithEvidenceId() {
        when(stateReader.stateOf(SESSION)).thenReturn(active("letter-shelley"));
        inJournal("letter-shelley");
        when(notes.saveAndFlush(any(JournalNote.class))).thenAnswer(inv -> {
            JournalNote n = inv.getArgument(0);
            ReflectionTestUtils.setField(n, "id", 4L);
            return n;
        });

        JournalNoteView view = service.addNote(SESSION, "letter-shelley", "ύποπτη υπογραφή", USER);

        assertThat(view.evidenceId()).isEqualTo("letter-shelley");
    }

    @Test
    void addNote_blankContent_isValidationError() {
        assertThatThrownBy(() -> service.addNote(SESSION, null, "   ", USER))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(notes, stateReader);
    }

    @Test
    void addNote_unrevealedEvidence_isRejected() {
        when(stateReader.stateOf(SESSION)).thenReturn(active("letter-shelley"));

        assertThatThrownBy(() -> service.addNote(SESSION, "secret-diary", "x", USER))
                .isInstanceOf(EvidenceNotRevealedException.class);
        verify(notes, never()).saveAndFlush(any());
    }

    @Test
    void addNote_revealedButNotInJournal_isConflict() {
        when(stateReader.stateOf(SESSION)).thenReturn(active("letter-shelley"));
        when(entries.existsBySessionIdAndEvidenceId(SESSION, "letter-shelley")).thenReturn(false);

        assertThatThrownBy(() -> service.addNote(SESSION, "letter-shelley", "x", USER))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.EVIDENCE_NOT_IN_JOURNAL));
    }

    @Test
    void addNote_completedMission_isConflict() {
        when(stateReader.stateOf(SESSION)).thenReturn(withStatus(Status.COMPLETED));

        assertThatThrownBy(() -> service.addNote(SESSION, null, "x", USER))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.SESSION_NOT_ACTIVE));
        verify(notes, never()).saveAndFlush(any());
    }

    // ---------- Συνδέσεις ----------

    @Test
    void addLink_isStoredNormalized_andCombinationUnlocksStage() {
        when(stateReader.stateOf(SESSION)).thenReturn(active("ev-a", "ev-b"));
        inJournal("ev-a", "ev-b");
        when(links.existsBySessionIdAndFirstEvidenceIdAndSecondEvidenceId(SESSION, "ev-a", "ev-b"))
                .thenReturn(false);
        saveLinkAssigningId();
        when(links.findBySessionIdOrderByCreatedAtAscIdAsc(SESSION)).thenReturn(List.of(link("ev-a", "ev-b")));
        when(progressService.applyAction(anyLong(), any(Action.class))).thenReturn(new Applied(
                new MissionState(Set.of("ev-a", "ev-b"), Set.of("stage-start", "stage-final"), Set.of(),
                        Status.ACTIVE)));

        // Δίνεται ανάποδα: η σύνδεση B↔A πρέπει να αποθηκευτεί ως A↔B.
        EvidenceLinkResult result = service.addLink(SESSION, "ev-b", "ev-a", " Σύνδεση ", USER);

        assertThat(result.link().id()).isEqualTo(5L);
        assertThat(result.link().firstEvidenceId()).isEqualTo("ev-a");
        assertThat(result.link().secondEvidenceId()).isEqualTo("ev-b");
        assertThat(result.link().label()).isEqualTo("Σύνδεση");
        assertThat(result.link().createdAt()).isEqualTo(NOW);
        assertThat(result.newlyUnlockedStageIds()).containsExactly("stage-final");

        ArgumentCaptor<Action> action = ArgumentCaptor.forClass(Action.class);
        verify(progressService).applyAction(org.mockito.ArgumentMatchers.eq(SESSION), action.capture());
        assertThat(((CombineEvidence) action.getValue()).evidenceIds()).isEqualTo(Set.of("ev-a", "ev-b"));
    }

    @Test
    void addLink_combinesTheWholeConnectedSet() {
        when(stateReader.stateOf(SESSION)).thenReturn(active("ev-a", "ev-b", "ev-c"));
        inJournal("ev-a", "ev-b");
        when(links.existsBySessionIdAndFirstEvidenceIdAndSecondEvidenceId(SESSION, "ev-a", "ev-b"))
                .thenReturn(false);
        saveLinkAssigningId();
        // Υπάρχει ήδη B↔C· η νέα σύνδεση A↔B κάνει το σύνολο {A, B, C}.
        when(links.findBySessionIdOrderByCreatedAtAscIdAsc(SESSION))
                .thenReturn(List.of(link("ev-b", "ev-c"), link("ev-a", "ev-b")));
        when(progressService.applyAction(anyLong(), any(Action.class)))
                .thenReturn(new Rejected(RejectionReason.INVALID_COMBINATION, "no rule"));

        service.addLink(SESSION, "ev-a", "ev-b", null, USER);

        ArgumentCaptor<Action> action = ArgumentCaptor.forClass(Action.class);
        verify(progressService).applyAction(org.mockito.ArgumentMatchers.eq(SESSION), action.capture());
        assertThat(((CombineEvidence) action.getValue()).evidenceIds()).isEqualTo(Set.of("ev-a", "ev-b", "ev-c"));
    }

    @Test
    void addLink_engineRejectsCombination_linkIsStillSaved() {
        when(stateReader.stateOf(SESSION)).thenReturn(active("ev-a", "ev-b"));
        inJournal("ev-a", "ev-b");
        when(links.existsBySessionIdAndFirstEvidenceIdAndSecondEvidenceId(SESSION, "ev-a", "ev-b"))
                .thenReturn(false);
        saveLinkAssigningId();
        when(links.findBySessionIdOrderByCreatedAtAscIdAsc(SESSION)).thenReturn(List.of(link("ev-a", "ev-b")));
        when(progressService.applyAction(anyLong(), any(Action.class)))
                .thenReturn(new Rejected(RejectionReason.INVALID_COMBINATION, "no rule"));

        EvidenceLinkResult result = service.addLink(SESSION, "ev-a", "ev-b", null, USER);

        assertThat(result.link().id()).isEqualTo(5L);
        assertThat(result.newlyUnlockedStageIds()).isEmpty();
    }

    @Test
    void addLink_toItself_isValidationError() {
        assertThatThrownBy(() -> service.addLink(SESSION, "ev-a", " ev-a ", null, USER))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(links, stateReader, progressService);
    }

    @Test
    void addLink_unrevealedEvidence_isRejected() {
        when(stateReader.stateOf(SESSION)).thenReturn(active("ev-a"));
        inJournal("ev-a");

        assertThatThrownBy(() -> service.addLink(SESSION, "ev-a", "ev-x", null, USER))
                .isInstanceOf(EvidenceNotRevealedException.class);
        verify(links, never()).saveAndFlush(any());
        verifyNoInteractions(progressService);
    }

    @Test
    void addLink_evidenceNotInJournal_isConflict() {
        when(stateReader.stateOf(SESSION)).thenReturn(active("ev-a", "ev-b"));
        inJournal("ev-a");
        when(entries.existsBySessionIdAndEvidenceId(SESSION, "ev-b")).thenReturn(false);

        assertThatThrownBy(() -> service.addLink(SESSION, "ev-a", "ev-b", null, USER))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.EVIDENCE_NOT_IN_JOURNAL));
        verify(links, never()).saveAndFlush(any());
    }

    @Test
    void addLink_alreadyLinked_isConflict_regardlessOfOrder() {
        when(stateReader.stateOf(SESSION)).thenReturn(active("ev-a", "ev-b"));
        inJournal("ev-a", "ev-b");
        when(links.existsBySessionIdAndFirstEvidenceIdAndSecondEvidenceId(SESSION, "ev-a", "ev-b"))
                .thenReturn(true);

        assertThatThrownBy(() -> service.addLink(SESSION, "ev-b", "ev-a", null, USER))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.EVIDENCE_ALREADY_LINKED));
        verify(links, never()).saveAndFlush(any());
        verifyNoInteractions(progressService);
    }

    @Test
    void addLink_concurrentDuplicate_isConflict() {
        when(stateReader.stateOf(SESSION)).thenReturn(active("ev-a", "ev-b"));
        inJournal("ev-a", "ev-b");
        when(links.existsBySessionIdAndFirstEvidenceIdAndSecondEvidenceId(SESSION, "ev-a", "ev-b"))
                .thenReturn(false);
        when(links.saveAndFlush(any(EvidenceLink.class)))
                .thenThrow(new DataIntegrityViolationException("uq_evidence_links_pair"));

        assertThatThrownBy(() -> service.addLink(SESSION, "ev-a", "ev-b", null, USER))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.EVIDENCE_ALREADY_LINKED));
        verifyNoInteractions(progressService);
    }

    @Test
    void addLink_completedMission_isConflict() {
        when(stateReader.stateOf(SESSION)).thenReturn(withStatus(Status.COMPLETED, "ev-a", "ev-b"));

        assertThatThrownBy(() -> service.addLink(SESSION, "ev-a", "ev-b", null, USER))
                .isInstanceOfSatisfying(ConflictException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.SESSION_NOT_ACTIVE));
        verify(links, never()).saveAndFlush(any());
    }

    // ---------- Λίστες ----------

    @Test
    void listLinks_mapsEntitiesToViews() {
        when(links.findBySessionIdOrderByCreatedAtAscIdAsc(SESSION)).thenReturn(List.of(link("b", "a")));

        var views = service.listLinks(SESSION);

        assertThat(views).hasSize(1);
        assertThat(views.get(0).firstEvidenceId()).isEqualTo("a");
        assertThat(views.get(0).secondEvidenceId()).isEqualTo("b");
    }
}