package com.team.mission.api;

import org.springframework.transaction.annotation.Transactional;

/**
 * Ανάγνωση της αποθηκευμένης κατάστασης μιας session (για διαδρομές και ημερολόγιο, Squad 2).
 * Ανύπαρκτη session → NotFoundException (404).
 */

public interface SessionStateReader {
    @Transactional(readOnly = true)
    SessionSnapshot snapshotOf(long sessionId);

    MissionState stateOf(long sessionId);
}