package com.team.journal.internal;

import com.team.journal.api.EvidenceLinkResult;
import com.team.journal.api.EvidenceLinkView;
import com.team.journal.api.JournalLinkService;
import com.team.journal.api.JournalNoteView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Γύρω από το {@link JournalLinkServiceImpl}: ξαναδοκιμάζει ΟΛΟΚΛΗΡΗ τη σύνδεση (νέο transaction)
 * όταν δύο μέλη αλλάζουν ταυτόχρονα την κατάσταση της session (E4-S4, ADR 005).
 * Δεν είναι @Transactional: κάθε προσπάθεια ανοίγει το δικό της transaction στην υλοποίηση.
 */
@Service
@Primary
class RetryingJournalLinkService implements JournalLinkService {

    private final JournalLinkService delegate;
    private final OptimisticRetry retry;

    @Autowired
    RetryingJournalLinkService(@Qualifier("journalLinkServiceImpl") JournalLinkService delegate) {
        this(delegate, new OptimisticRetry());
    }

    RetryingJournalLinkService(JournalLinkService delegate, OptimisticRetry retry) {
        this.delegate = delegate;
        this.retry = retry;
    }

    @Override
    public JournalNoteView addNote(long sessionId, String evidenceId, String content, long authorUserId) {
        return delegate.addNote(sessionId, evidenceId, content, authorUserId);
    }

    @Override
    public List<JournalNoteView> listNotes(long sessionId) {
        return delegate.listNotes(sessionId);
    }

    @Override
    public EvidenceLinkResult addLink(long sessionId, String firstEvidenceId, String secondEvidenceId,
                                      String label, long createdByUserId) {
        return retry.execute(() -> delegate.addLink(
                sessionId, firstEvidenceId, secondEvidenceId, label, createdByUserId));
    }

    @Override
    public List<EvidenceLinkView> listLinks(long sessionId) {
        return delegate.listLinks(sessionId);
    }
}