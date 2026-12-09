package com.team.journal;

import com.team.journal.api.JournalEntryView;
import com.team.journal.api.JournalService;
import com.team.mission.api.MissionState;
import com.team.mission.api.SessionStateReader;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class JournalServiceImpl implements JournalService {

    private final JournalEntryRepository repository;
    private final SessionStateReader sessionStateReader;

    public JournalServiceImpl(JournalEntryRepository repository,
                              SessionStateReader sessionStateReader) {
        this.repository = repository;
        this.sessionStateReader = sessionStateReader;
    }

    /** E4-S1 T3: μόνο στοιχείο που έχει αποκαλυφθεί. */
    @Override
    @Transactional
    public JournalEntryView addEntry(long sessionId, String evidenceId, long addedByUserId) {
        MissionState state = sessionStateReader.stateOf(sessionId);
        if (state == null || !state.revealedEvidenceIds().contains(evidenceId)) {
            throw new ForbiddenEvidenceException("Evidence is not revealed: " + evidenceId);
        }

        if (repository.existsBySessionIdAndEvidenceId(sessionId, evidenceId)) {
            throw new DuplicateJournalEntryException("Evidence already in journal: " + evidenceId);
        }

        try {
            JournalEntry saved = repository.saveAndFlush(
                    new JournalEntry(sessionId, evidenceId, addedByUserId));
            return toView(saved);
        } catch (DataIntegrityViolationException e) {
            // ταυτόχρονη προσθήκη από άλλο μέλος (unique constraint)
            throw new DuplicateJournalEntryException("Evidence already in journal: " + evidenceId);
        }
    }

    /** E4-S2 T1: ταξινόμηση κατά createdAt ASC και μετά id. */
    @Override
    @Transactional(readOnly = true)
    public List<JournalEntryView> listEntries(long sessionId) {
        return repository.findBySessionIdOrderByCreatedAtAscIdAsc(sessionId).stream()
                .map(this::toView)
                .toList();
    }

    private JournalEntryView toView(JournalEntry e) {
        return new JournalEntryView(
                e.getId(), e.getSessionId(), e.getEvidenceId(),
                e.getAddedBy(), e.getCreatedAt());
    }
}