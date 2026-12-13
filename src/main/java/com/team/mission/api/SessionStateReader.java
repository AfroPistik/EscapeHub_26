package com.team.mission.api;

/**
 * Ανάγνωση της αποθηκευμένης κατάστασης μιας session (για διαδρομές και ημερολόγιο, Squad 2).
 * Ανύπαρκτη session → NotFoundException (404).
 */
public interface SessionStateReader {

    SessionSnapshot snapshotOf(long sessionId);

    MissionState stateOf(long sessionId);
}