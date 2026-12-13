package com.team.mission.session;

import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.InspectItem;
import com.team.mission.api.Rejected;
import com.team.mission.api.StepAccepted;
import com.team.mission.api.SubmitAnswer;
import jakarta.validation.Valid;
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

    /** Συνέχιση αποστολής: η session με την αποθηκευμένη πρόοδο. 404 αν δεν υπάρχει, 403 αν δεν είσαι μέλος. */
    @GetMapping("/{id}")
    public SessionDetailsResponse get(@PathVariable long id) {
        sessionAccessService.requireMemberAccess(id);
        return queryService.getDetails(id);
    }

    @PostMapping("/{id}/answers")
    public ResponseEntity<?> answer(@PathVariable long id, @Valid @RequestBody AnswerRequest request) {
        return perform(id, new SubmitAnswer(request.puzzleId(), request.answer()));
    }

    @PostMapping("/{id}/inspect")
    public ResponseEntity<?> inspect(@PathVariable long id, @Valid @RequestBody InspectRequest request) {
        return perform(id, new InspectItem(request.itemId()));
    }

    @PostMapping("/{id}/combine")
    public ResponseEntity<?> combine(@PathVariable long id, @Valid @RequestBody CombineRequest request) {
        return perform(id, new CombineEvidence(request.evidenceIds()));
    }

    /**
     * Κοινή ροή κάθε ενέργειας: έλεγχος μέλους, εφαρμογή μέσω της μηχανής,
     * 200 με τη νέα κατάσταση ή σφάλμα με τον κωδικό απόρριψης (χωρίς αλλαγή κατάστασης).
     */
    private ResponseEntity<?> perform(long id, Action action) {
        sessionAccessService.requireMemberAccess(id);
        ApplyResult result = progressService.applyAction(id, action);
        return switch (result) {
            case Applied applied -> ResponseEntity.ok(queryService.getDetails(id));
            case StepAccepted step -> ResponseEntity.ok(step);
            case Rejected rejected -> ResponseEntity
                    .status(RejectionStatusMapper.statusFor(rejected.code()))
                    .body(ActionRejectedResponse.from(rejected));
        };
    }
}

