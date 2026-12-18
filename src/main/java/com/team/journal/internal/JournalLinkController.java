package com.team.journal.internal;

import com.team.journal.api.EvidenceLinkResult;
import com.team.journal.api.EvidenceLinkView;
import com.team.journal.api.JournalLinkService;
import com.team.journal.api.JournalNoteView;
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

/** E4-S3: σημειώσεις και συσχετίσεις στοιχείων. Μόνο τα μέλη της ομάδας έχουν πρόσβαση. */
@RestController
@RequestMapping("/api/sessions/{id}/journal")
class JournalLinkController {

    private final JournalLinkService linkService;
    private final CurrentUserService currentUserService;
    private final SessionAccessService sessionAccessService;

    JournalLinkController(JournalLinkService linkService,
                          CurrentUserService currentUserService,
                          SessionAccessService sessionAccessService) {
        this.linkService = linkService;
        this.currentUserService = currentUserService;
        this.sessionAccessService = sessionAccessService;
    }

    @PostMapping("/notes")
    ResponseEntity<JournalNoteView> addNote(@PathVariable("id") long sessionId,
                                            @Valid @RequestBody AddJournalNoteRequest request) {
        sessionAccessService.requireMemberAccess(sessionId); // 404 / 403
        long userId = currentUserService.getCurrentUserId();
        JournalNoteView view = linkService.addNote(sessionId, request.evidenceId(), request.content(), userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(view);
    }

    @GetMapping("/notes")
    List<JournalNoteView> listNotes(@PathVariable("id") long sessionId) {
        sessionAccessService.requireMemberAccess(sessionId); // 404 / 403
        return linkService.listNotes(sessionId);
    }

    @PostMapping("/links")
    ResponseEntity<EvidenceLinkResult> addLink(@PathVariable("id") long sessionId,
                                               @Valid @RequestBody AddEvidenceLinkRequest request) {
        sessionAccessService.requireMemberAccess(sessionId); // 404 / 403
        long userId = currentUserService.getCurrentUserId();
        EvidenceLinkResult result = linkService.addLink(
                sessionId, request.firstEvidenceId(), request.secondEvidenceId(), request.label(), userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @GetMapping("/links")
    List<EvidenceLinkView> listLinks(@PathVariable("id") long sessionId) {
        sessionAccessService.requireMemberAccess(sessionId); // 404 / 403
        return linkService.listLinks(sessionId);
    }
}
