package com.team.mission.session;

import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.ContributionAccepted;
import com.team.mission.api.InspectItem;
import com.team.mission.api.Rejected;
import com.team.mission.api.StepAccepted;
import com.team.mission.api.SubmitAnswer;
import com.team.puzzle.CollaborativeStatus;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints πάνω σε μια υπάρχουσα session. Μόνο τα μέλη της ομάδας της session έχουν πρόσβαση.
 */
@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    private final SessionAccessService sessionAccessService;
    private final MissionSessionQueryService queryService;
    private final MissionProgressService progressService;
    private final CollaborativeStatusService collaborativeStatusService;

    public SessionController(SessionAccessService sessionAccessService,
                             MissionSessionQueryService queryService,
                             MissionProgressService progressService,
                             CollaborativeStatusService collaborativeStatusService) {
        this.sessionAccessService = sessionAccessService;
        this.queryService = queryService;
        this.progressService = progressService;
        this.collaborativeStatusService = collaborativeStatusService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<SessionDetailsResponse> details(@PathVariable("id") long sessionId) {
        sessionAccessService.requireMemberAccess(sessionId);
        return ResponseEntity.ok(queryService.getDetails(sessionId));
    }

    /** Κατάσταση γρίφου συνεργασίας (π.χ. WAITING_FOR_PARTNER) για τον τρέχοντα χρήστη. */
    @GetMapping("/{id}/collaborative/{puzzleId}")
    public ResponseEntity<CollaborativeStatus> collaborativeStatus(@PathVariable("id") long sessionId,
                                                                   @PathVariable String puzzleId) {
        sessionAccessService.requireMemberAccess(sessionId);
        return ResponseEntity.ok(collaborativeStatusService.statusOf(sessionId, puzzleId));
    }

    @PostMapping("/{id}/answers")
    public ResponseEntity<?> answer(@PathVariable("id") long sessionId,
                                    @Valid @RequestBody AnswerRequest request) {
        return apply(sessionId, new SubmitAnswer(request.puzzleId(), request.answer()));
    }

    @PostMapping("/{id}/inspect")
    public ResponseEntity<?> inspect(@PathVariable("id") long sessionId,
                                     @Valid @RequestBody InspectRequest request) {
        return apply(sessionId, new InspectItem(request.itemId()));
    }

    @PostMapping("/{id}/combine")
    public ResponseEntity<?> combine(@PathVariable("id") long sessionId,
                                     @Valid @RequestBody CombineRequest request) {
        return apply(sessionId, new CombineEvidence(request.evidenceIds()));
    }

    private ResponseEntity<?> apply(long sessionId, Action action) {
        sessionAccessService.requireMemberAccess(sessionId);
        ApplyResult result = progressService.applyAction(sessionId, action);

        // Το ApplyResult είναι sealed: το switch είναι εξαντλητικό, χωρίς default και χωρίς cast.
        return switch (result) {
            case Applied applied -> ResponseEntity.ok(queryService.getDetails(sessionId));
            // Σωστό ενδιάμεσο βήμα sequence: 200 με puzzleId, completedSteps, totalSteps.
            case StepAccepted accepted -> ResponseEntity.ok(accepted);
            // Σωστό κομμάτι συνεργασίας: 200 με την ίδια JSON του GET /collaborative/{puzzleId}.
            case ContributionAccepted accepted -> ResponseEntity.ok(accepted.status());
            case Rejected rejected -> ResponseEntity.status(statusFor(rejected))
                    .body(ActionRejectedResponse.from(rejected));
        };
    }

    private static HttpStatus statusFor(Rejected rejected) {
        return switch (rejected.code()) {
            // Το αντικείμενο (puzzle / evidence) δεν υπάρχει στον ορισμό της αποστολής.
            case PUZZLE_NOT_FOUND, EVIDENCE_NOT_FOUND -> HttpStatus.NOT_FOUND;

            // Η ενέργεια δεν επιτρέπεται ακόμα: κλειδωμένο στάδιο / αποδεικτικό που δεν έχει αποκαλυφθεί.
            case STAGE_LOCKED, EVIDENCE_LOCKED, EVIDENCE_NOT_REVEALED, INSUFFICIENT_EVIDENCE ->
                    HttpStatus.FORBIDDEN;

            // Η ενέργεια έχει ήδη γίνει: το puzzle είναι λυμένο ή το evidence αποκαλυμμένο.
            case PUZZLE_ALREADY_SOLVED, ALREADY_REVEALED -> HttpStatus.CONFLICT;

            case INCORRECT_ANSWER -> HttpStatus.UNPROCESSABLE_CONTENT;

            // Παραμένουν 400, όπως πριν, ώστε να μην αλλάξει η συμπεριφορά άλλων tests.
            case INVALID_INPUT, MISSION_NOT_ACTIVE, UNSUPPORTED_ACTION, PREREQUISITE_NOT_SOLVED,
                 INVALID_COMBINATION, STAGE_ALREADY_UNLOCKED -> HttpStatus.BAD_REQUEST;
        };
    }
}
