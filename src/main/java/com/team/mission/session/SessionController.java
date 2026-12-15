package com.team.mission.session;

import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.InspectItem;
import com.team.mission.api.Rejected;
import com.team.mission.api.SubmitAnswer;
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

    public SessionController(SessionAccessService sessionAccessService,
                             MissionSessionQueryService queryService,
                             MissionProgressService progressService) {
        this.sessionAccessService = sessionAccessService;
        this.queryService = queryService;
        this.progressService = progressService;
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<SessionDetailsResponse> details(@PathVariable long sessionId) {
        sessionAccessService.requireMemberAccess(sessionId);
        return ResponseEntity.ok(queryService.getDetails(sessionId));
    }

    // ΔΙΟΡΘΩΣΗ: "/answer" -> "/answers", ώστε να ταιριάζει με το συμβόλαιο των tests
    @PostMapping("/{sessionId}/answers")
    public ResponseEntity<?> answer(@PathVariable long sessionId,
                                    @Valid @RequestBody AnswerRequest request) {
        return apply(sessionId, new SubmitAnswer(request.puzzleId(), request.answer()));
    }

    @PostMapping("/{sessionId}/inspect")
    public ResponseEntity<?> inspect(@PathVariable long sessionId,
                                     @Valid @RequestBody InspectRequest request) {
        return apply(sessionId, new InspectItem(request.itemId()));
    }

    @PostMapping("/{sessionId}/combine")
    public ResponseEntity<?> combine(@PathVariable long sessionId,
                                     @Valid @RequestBody CombineRequest request) {
        return apply(sessionId, new CombineEvidence(request.evidenceIds()));
    }

    private ResponseEntity<?> apply(long sessionId, Action action) {
        sessionAccessService.requireMemberAccess(sessionId);
        ApplyResult result = progressService.applyAction(sessionId, action);

        if (result instanceof Applied) {
            return ResponseEntity.ok(queryService.getDetails(sessionId));
        }
        Rejected rejected = (Rejected) result;
        return ResponseEntity.status(statusFor(rejected))
                .body(ActionRejectedResponse.from(rejected));
    }

    private static HttpStatus statusFor(Rejected rejected) {
        return switch (rejected.code()) {
            case STAGE_LOCKED -> HttpStatus.FORBIDDEN;
            case ALREADY_REVEALED -> HttpStatus.CONFLICT;
            default -> HttpStatus.BAD_REQUEST;
        };
    }
}
