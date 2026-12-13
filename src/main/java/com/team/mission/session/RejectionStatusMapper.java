package com.team.mission.session;

import com.team.mission.api.RejectionReason;
import org.springframework.http.HttpStatus;

/**
 * Αντιστοίχιση των κωδικών απόρριψης της μηχανής (Squad 2) σε HTTP status.
 * Κλειδωμένο → 403, σύγκρουση με την κατάσταση → 409, δεν υπάρχει → 404,
 * λάθος είσοδος → 400, λάθος απάντηση / συνδυασμός → 422.
 */
public final class RejectionStatusMapper {

    private RejectionStatusMapper() {
    }

    public static HttpStatus statusFor(RejectionReason reason) {
        return switch (reason) {
            case INVALID_INPUT, UNSUPPORTED_ACTION -> HttpStatus.BAD_REQUEST;
            case STAGE_LOCKED, PREREQUISITE_NOT_SOLVED, EVIDENCE_LOCKED,
                 EVIDENCE_NOT_REVEALED, INSUFFICIENT_EVIDENCE -> HttpStatus.FORBIDDEN;
            case PUZZLE_NOT_FOUND, EVIDENCE_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case MISSION_NOT_ACTIVE, PUZZLE_ALREADY_SOLVED, ALREADY_REVEALED,
                 STAGE_ALREADY_UNLOCKED -> HttpStatus.CONFLICT;
            case INCORRECT_ANSWER, INVALID_COMBINATION -> HttpStatus.UNPROCESSABLE_CONTENT;
        };
    }
}