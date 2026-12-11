package com.team.journal.internal;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import com.team.journal.api.EvidenceNotRevealedException;
import com.team.journal.api.JournalEntryView;
import com.team.journal.api.JournalService;
import com.team.mission.api.MissionState;
import com.team.mission.api.SessionStateReader;
import com.team.mission.model.Status;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

@Service
class JournalServiceImpl implements JournalService {

    private final JournalEntryRepository repository;
    private final SessionStateReader stateReader;
    private final Clock clock;

    JournalServiceImpl(JournalEntryRepository repository,
                       SessionStateReader stateReader,
                       Clock clock) {
        this.repository = repository;
        this.stateReader = stateReader;
        this.clock = clock;
    }

    @Override
    @Transactional
    public JournalEntryView addEntry(long sessionId, String evidenceId, long addedByUserId) {
        String id = evidenceId == null ? null : evidenceId.trim();

        MissionState state = stateReader.stateOf(sessionId);

        // Το ημερολόγιο γράφεται μόνο όσο η αποστολή είναι σε εξέλιξη.
        if (state.status() != Status.ACTIVE) {
            throw new ConflictException(ErrorCode.SESSION_NOT_ACTIVE,
                    "Η αποστολή δεν είναι ενεργή· το ημερολόγιο δεν δέχεται νέες καταχωρήσεις");
        }

        // E4-S1 T3: μόνο στοιχείο που έχει αποκαλυφθεί μπαίνει στο ημερολόγιο.
        if (id == null || !state.revealedEvidenceIds().contains(id)) {
            throw new EvidenceNotRevealedException(sessionId, id);
        }

        // Το ίδιο στοιχείο μπαίνει μία φορά ανά session (409). Ο έλεγχος καλύπτει τον
        // συνηθισμένο διπλό κλικ· το UNIQUE (session_id, evidence_id) της βάσης καλύπτει το race.
        if (repository.existsBySessionIdAndEvidenceId(sessionId, id)) {
            throw alreadyInJournal(id);
        }

        try {
            JournalEntry saved = repository.saveAndFlush(
                    new JournalEntry(sessionId, id, addedByUserId, clock.instant()));
            return toView(saved);
        } catch (DataIntegrityViolationException e) {
            // Δύο μέλη πρόσθεσαν το ίδιο στοιχείο ταυτόχρονα και κέρδισε το άλλο.
            throw alreadyInJournal(id);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<JournalEntryView> listEntries(long sessionId) {
        return repository.findBySessionIdOrderByCreatedAtAscIdAsc(sessionId).stream()
                .map(JournalServiceImpl::toView)
                .toList();
    }

    private static ConflictException alreadyInJournal(String evidenceId) {
        return new ConflictException(ErrorCode.EVIDENCE_ALREADY_IN_JOURNAL,
                "Το στοιχείο '" + evidenceId + "' υπάρχει ήδη στο ημερολόγιο");
    }

    private static JournalEntryView toView(JournalEntry e) {
        return new JournalEntryView(
                e.getId(), e.getSessionId(), e.getEvidenceId(), e.getAddedBy(), e.getCreatedAt());
    }
}