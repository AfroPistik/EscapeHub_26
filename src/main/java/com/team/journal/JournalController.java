package com.team.journal;

import com.team.journal.api.JournalEntryView;
import com.team.journal.api.JournalService;
import com.team.mission.session.SessionAccessService; // TODO: πραγματικό package (PR #201, Squad 1)
import com.team.user.CurrentUserService; // TODO: πραγματικό package του Squad 1
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/sessions/{sessionId}/journal")
public class JournalController {

    private final JournalService journalService;
    private final CurrentUserService currentUserService;
    private final SessionAccessService sessionAccessService;

    public JournalController(JournalService journalService,
                             CurrentUserService currentUserService,
                             SessionAccessService sessionAccessService) {
        this.journalService = journalService;
        this.currentUserService = currentUserService;
        this.sessionAccessService = sessionAccessService;
    }

    /** E4-S1 T2 */
    @PostMapping
    public ResponseEntity<JournalEntryView> addEntry(
            @PathVariable("sessionId") long sessionId,
            @RequestBody AddJournalEntryRequest request) {

        // 404 αν δεν υπάρχει η session, 403 αν ο χρήστης δεν είναι μέλος (E10-S2)
        sessionAccessService.requireMemberAccess(sessionId);

        if (request == null || request.evidenceId() == null || request.evidenceId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "evidenceId is required");
        }

        // Ο χρήστης προέρχεται πάντα από το CurrentUserService, ποτέ από το body.
        long userId = currentUserService.getCurrentUserId();
        JournalEntryView created =
                journalService.addEntry(sessionId, request.evidenceId().trim(), userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /** E4-S2 T1 */
    @GetMapping
    public List<JournalEntryView> listEntries(@PathVariable("sessionId") long sessionId) {
        // E4-S2 T2: μόνο μέλη της ομάδας (404 / 403 από το SessionAccessService)
        sessionAccessService.requireMemberAccess(sessionId);
        return journalService.listEntries(sessionId);
    }

}