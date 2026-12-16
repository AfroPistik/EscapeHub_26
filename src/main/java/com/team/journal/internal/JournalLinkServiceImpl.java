package com.team.journal.internal;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import com.team.common.error.ValidationException;
import com.team.journal.api.EvidenceLinkResult;
import com.team.journal.api.EvidenceLinkView;
import com.team.journal.api.EvidenceNotRevealedException;
import com.team.journal.api.JournalLinkService;
import com.team.journal.api.JournalNoteView;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.MissionState;
import com.team.mission.api.SessionStateReader;
import com.team.mission.model.Status;
import com.team.mission.session.MissionProgressService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Set;

@Service
class JournalLinkServiceImpl implements JournalLinkService {

    private final JournalNoteRepository notes;
    private final EvidenceLinkRepository links;
    private final JournalEntryRepository entries;
    private final SessionStateReader stateReader;
    private final MissionProgressService progressService;
    private final Clock clock;

    JournalLinkServiceImpl(JournalNoteRepository notes,
                           EvidenceLinkRepository links,
                           JournalEntryRepository entries,
                           SessionStateReader stateReader,
                           MissionProgressService progressService,
                           Clock clock) {
        this.notes = notes;
        this.links = links;
        this.entries = entries;
        this.stateReader = stateReader;
        this.progressService = progressService;
        this.clock = clock;
    }

    // ---------- Σημειώσεις ----------

    @Override
    @Transactional
    public JournalNoteView addNote(long sessionId, String evidenceId, String content, long authorUserId) {
        String text = strip(content);
        if (text == null) {
            throw new ValidationException("Η σημείωση δεν μπορεί να είναι κενή");
        }
        String evidence = strip(evidenceId);

        MissionState state = requireActive(sessionId);
        if (evidence != null) {
            requireInJournal(sessionId, state, evidence);
        }

        JournalNote saved = notes.saveAndFlush(
                new JournalNote(sessionId, evidence, authorUserId, text, clock.instant()));
        return toView(saved);

    }

    @Override
    @Transactional(readOnly = true)
    public List<JournalNoteView> listNotes(long sessionId) {
        return notes.findBySessionIdOrderByCreatedAtAscIdAsc(sessionId).stream()
                .map(JournalLinkServiceImpl::toView)
                .toList();
    }

    // ---------- Συνδέσεις ----------

    @Override
    @Transactional
    public EvidenceLinkResult addLink(long sessionId, String firstEvidenceId, String secondEvidenceId,
                                      String label, long createdByUserId) {
        String a = strip(firstEvidenceId);
        String b = strip(secondEvidenceId);
        if (a == null || b == null) {
            throw new ValidationException("Χρειάζονται δύο στοιχεία για σύνδεση");
        }
        if (a.equals(b)) {
            throw new ValidationException("Δεν μπορείς να συνδέσεις ένα στοιχείο με τον εαυτό του");
        }

        MissionState state = requireActive(sessionId);
        requireInJournal(sessionId, state, a);
        requireInJournal(sessionId, state, b);

        EvidenceLinkGraph.Edge edge = EvidenceLinkGraph.edge(a, b);
        // Ο έλεγχος καλύπτει τον συνηθισμένο διπλό κλικ· το μοναδικό ευρετήριο της βάσης καλύπτει το race.
        if ((boolean) links.existsBySessionIdAndFirstEvidenceIdAndSecondEvidenceId(sessionId, edge.first(), edge.second())) {
            throw alreadyLinked(edge);
        }

        EvidenceLink saved;
        try {
            saved = links.saveAndFlush(
                    new EvidenceLink(sessionId, edge, strip(label), createdByUserId, clock.instant()));
        } catch (DataIntegrityViolationException e) {
            // Δύο μέλη έφτιαξαν την ίδια σύνδεση ταυτόχρονα και κέρδισε το άλλο.
            throw alreadyLinked(edge);
        }

        List<String> unlocked = applyCombination(sessionId, state, edge.first());
        return new EvidenceLinkResult(toView(saved), unlocked);


    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceLinkView> listLinks(long sessionId) {
        return links.findBySessionIdOrderByCreatedAtAscIdAsc(sessionId).stream()
                .map(JournalLinkServiceImpl::toView)
                .toList();
    }

    /**
     * Οι συνδέσεις μετράνε για κανόνες συνδυασμού: το συνδεδεμένο σύνολο του νέου ζεύγους
     * δίνεται στη μηχανή ως CombineEvidence. Αν η μηχανή το απορρίψει (κανένας κανόνας δεν
     * ταιριάζει ή το στάδιο είναι ήδη ξεκλείδωτο), η σύνδεση παραμένει έγκυρη, απλώς δεν
     * ξεκλειδώνει κάτι.
     */
    private List<String> applyCombination(long sessionId, MissionState before, String start) {
        List<EvidenceLinkGraph.Edge> edges = links.findBySessionIdOrderByCreatedAtAscIdAsc(sessionId).stream()
                .map(l -> new EvidenceLinkGraph.Edge(l.getFirstEvidenceId(), l.getSecondEvidenceId()))
                .toList();
        Set<String> component = EvidenceLinkGraph.componentOf(start, edges);

        ApplyResult result = progressService.applyAction(sessionId, new CombineEvidence(component));
        if (result instanceof Applied applied) {
            return applied.newState().unlockedStageIds().stream()
                    .filter(stage -> !before.unlockedStageIds().contains(stage))
                    .sorted()
                    .toList();
        }
        return List.of();
    }

    // ---------- Έλεγχοι ----------

    /** Όπως στο E4-S1: το ημερολόγιο γράφεται μόνο όσο η αποστολή είναι σε εξέλιξη. */
    private MissionState requireActive(long sessionId) {
        MissionState state = stateReader.stateOf(sessionId);
        if (state.status() != Status.ACTIVE) {
            throw new ConflictException(ErrorCode.SESSION_NOT_ACTIVE,
                    "Η αποστολή δεν είναι ενεργή· το ημερολόγιο δεν δέχεται νέες σημειώσεις ή συνδέσεις");
        }
        return state;
    }

    private void requireInJournal(long sessionId, MissionState state, String evidenceId) {
        if (!state.revealedEvidenceIds().contains(evidenceId)) {
            throw new EvidenceNotRevealedException(sessionId, evidenceId);
        }
        if (!entries.existsBySessionIdAndEvidenceId(sessionId, evidenceId)) {
            throw new ConflictException(ErrorCode.EVIDENCE_NOT_IN_JOURNAL,
                    "Το στοιχείο '" + evidenceId + "' δεν έχει προστεθεί στο ημερολόγιο");
        }
    }

    private static ConflictException alreadyLinked(EvidenceLinkGraph.Edge edge) {
        return new ConflictException(ErrorCode.EVIDENCE_ALREADY_LINKED,
                "Τα στοιχεία '" + edge.first() + "' και '" + edge.second() + "' είναι ήδη συνδεδεμένα");
    }

    private static String strip(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    private static JournalNoteView toView(JournalNote n) {
        return new JournalNoteView(
                n.getId(), n.getSessionId(), n.getEvidenceId(), n.getAuthorId(), n.getContent(), n.getCreatedAt());
    }

    private static EvidenceLinkView toView(EvidenceLink l) {
        return new EvidenceLinkView(
                l.getId(), l.getSessionId(), l.getFirstEvidenceId(), l.getSecondEvidenceId(),
                l.getLabel(), l.getCreatedBy(), l.getCreatedAt());
    }
}
