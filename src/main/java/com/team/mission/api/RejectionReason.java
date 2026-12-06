package com.team.mission.api;

/** Κωδικοί απόρριψης, ώστε οι άλλες ομάδες να τους αντιστοιχίζουν σε HTTP codes (403, 409 κ.λπ.). */
public enum RejectionReason {
    INVALID_INPUT,
    MISSION_NOT_ACTIVE,
    UNSUPPORTED_ACTION,
    PUZZLE_NOT_FOUND,
    PUZZLE_ALREADY_SOLVED,
    PREREQUISITE_NOT_SOLVED,
    STAGE_LOCKED,
    INCORRECT_ANSWER,
    EVIDENCE_NOT_FOUND,
    EVIDENCE_LOCKED,
    ALREADY_REVEALED,
    INSUFFICIENT_EVIDENCE,
    EVIDENCE_NOT_REVEALED,
    INVALID_COMBINATION,
    STAGE_ALREADY_UNLOCKED
}