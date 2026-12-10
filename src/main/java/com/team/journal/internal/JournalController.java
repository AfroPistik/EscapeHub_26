package com.team.journal.internal;

import com.team.journal.api.JournalEntryView;
import com.team.journal.api.JournalService;
// import ...CurrentUserService;       (το έχεις ήδη σωστό)
// import ...SessionAccessService;     (Alt+Enter)
import com.team.mission.session.SessionAccessService;
import com.team.user.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sessions/{id}/journal")
class JournalController {

    private final JournalService journalService;
    private final CurrentUserService currentUserService;
    private final SessionAccessService sessionAccessService;

    JournalController(JournalService journalService,
                      CurrentUserService currentUserService,
                      SessionAccessService sessionAccessService) {
        this.journalService = journalService;
        this.currentUserService = currentUserService;
        this.sessionAccessService = sessionAccessService;
    }

    /** E4-S1 T2 */
    @PostMapping
    ResponseEntity<JournalEntryView> addEntry(@PathVariable("id") long sessionId,
                                              @Valid @RequestBody AddJournalEntryRequest request) {
        sessionAccessService.requireMemberAccess(sessionId); // 404 / 403
        long userId = currentUserService.getCurrentUserId();
        JournalEntryView view = journalService.addEntry(sessionId, request.evidenceId(), userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(view);
    }

    /** E4-S2 T1 + T2 */
    @GetMapping
    List<JournalEntryView> listEntries(@PathVariable("id") long sessionId) {
        sessionAccessService.requireMemberAccess(sessionId); // 404 / 403
        return journalService.listEntries(sessionId);
    }
}