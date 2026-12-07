package com.example.project.journal.service;

import com.example.project.journal.dto.JournalEntryView;
import com.example.project.journal.model.JournalEntry;
import com.example.project.journal.repository.JournalRepository;
import com.example.project.session.repository.SessionRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class JournalService {

    private final CurrentUserService currentUserService;
    private final SessionRepository sessionRepository;
    private final JournalRepository journalRepository;

    public JournalService(
            CurrentUserService currentUserService,
            SessionRepository sessionRepository,
            JournalRepository journalRepository) {
        this.currentUserService = currentUserService;
        this.sessionRepository = sessionRepository;
        this.journalRepository = journalRepository;
    }

    public List<JournalEntryView> listEntries(String sessionId, String order) {
        // T2: Λήψη τρέχοντος χρήστη μέσω CurrentUserService -> 401 αν δεν υπάρχει
        var currentUser = currentUserService.getCurrentUser()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Μη εξουσιοδοτημένη πρόσβαση."));

        // Έλεγχος αν υπάρχει η συνεδρία -> 404
        if (!sessionRepository.existsById(sessionId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Η συνεδρία δεν βρέθηκε.");
        }

        // T2: Έλεγχος αν ο χρήστης είναι μέλος της ομάδας μέσω CurrentUserService -> 403
        boolean isMember = currentUserService.isMemberOfSession(currentUser.getId(), sessionId);
        if (!isMember) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Απαγορεύεται η πρόσβαση. Δεν είστε μέλος αυτής της ομάδας.");
        }

        // T1: Ταξινόμηση κατά createdAt (προεπιλογή DESC, ή ASC αν ζητηθεί)
        Sort.Direction direction = "ASC".equalsIgnoreCase(order)
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        List<JournalEntry> entries = journalRepository.findBySessionId(
                sessionId, Sort.by(direction, "createdAt"));

        return entries.stream()
                .map(this::toView)
                .toList();
    }

    private JournalEntryView toView(JournalEntry entry) {
        return new JournalEntryView(
                entry.getId(),
                entry.getSessionId(),
                entry.getEvidenceId(),
                entry.getAddedByUserId(),
                entry.getCreatedAt()
        );
    }
}
