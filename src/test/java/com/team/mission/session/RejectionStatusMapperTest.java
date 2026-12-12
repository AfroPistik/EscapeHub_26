package com.team.mission.session;

import com.team.mission.api.RejectionReason;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RejectionStatusMapperTest {

    @ParameterizedTest
    @CsvSource({
            "INVALID_INPUT, 400",
            "UNSUPPORTED_ACTION, 400",
            "STAGE_LOCKED, 403",
            "PREREQUISITE_NOT_SOLVED, 403",
            "EVIDENCE_LOCKED, 403",
            "EVIDENCE_NOT_REVEALED, 403",
            "INSUFFICIENT_EVIDENCE, 403",
            "PUZZLE_NOT_FOUND, 404",
            "EVIDENCE_NOT_FOUND, 404",
            "MISSION_NOT_ACTIVE, 409",
            "PUZZLE_ALREADY_SOLVED, 409",
            "ALREADY_REVEALED, 409",
            "STAGE_ALREADY_UNLOCKED, 409",
            "INCORRECT_ANSWER, 422",
            "INVALID_COMBINATION, 422"
    })
    void mapsEachRejectionReasonToItsHttpStatus(RejectionReason reason, int expectedStatus) {
        assertEquals(expectedStatus, RejectionStatusMapper.statusFor(reason).value());
    }
}