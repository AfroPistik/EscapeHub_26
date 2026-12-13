package com.team.mission.session;

import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;

import java.time.Instant;

/**
 * Απάντηση όταν η μηχανή απορρίπτει μια ενέργεια. Ίδιο σχήμα με το ErrorResponse
 * (code, message, timestamp), αλλά με τον ακριβή κωδικό της μηχανής, π.χ. STAGE_LOCKED.
 */
public record ActionRejectedResponse(RejectionReason code, String message, Instant timestamp) {

    public static ActionRejectedResponse from(Rejected rejected) {
        return new ActionRejectedResponse(rejected.code(), rejected.reason(), Instant.now());
    }
}