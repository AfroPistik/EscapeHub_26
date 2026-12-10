package com.team.journal.internal;

import com.team.journal.api.EvidenceNotRevealedException;
import com.team.journal.api.JournalEntryView;
import com.team.journal.api.JournalService;
import com.team.mission.api.MissionState;
import com.team.mission.api.SessionStateReader;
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
        // E4-S1 T3: μόνο στοιχείο που έχει αποκαλυφθεί μπαίνει στο ημερολόγιο.
        MissionState state = stateReader.stateOf(sessionId);
        if (!state.revealedEvidenceIds().contains(evidenceId)) {
            throw new EvidenceNotRevealedException(sessionId, evidenceId);
        }
        JournalEntry saved = repository.save(
                new JournalEntry(sessionId, evidenceId, addedByUserId, clock.instant()));
        return toView(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JournalEntryView> listEntries(long sessionId) {
        return repository.findBySessionIdOrderByCreatedAtAscIdAsc(sessionId).stream()
                .map(JournalServiceImpl::toView)
                .toList();
    }

    private static JournalEntryView toView(JournalEntry e) {
        return new JournalEntryView(
                e.getId(), e.getSessionId(), e.getEvidenceId(), e.getAddedBy(), e.getCreatedAt());
    }
}