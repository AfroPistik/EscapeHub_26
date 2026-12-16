package com.team.external;

import java.util.Optional;

/**
 * Πηγή των αποθηκευμένων snapshots. Οι σωστές απαντήσεις των γρίφων external-lookup
 * προέρχονται από εδώ και όχι από ζωντανή κλήση (ADR 004).
 */
public interface SnapshotStore {

    /** Το snapshot του γρίφου, ή κενό αν δεν υπάρχει. */
    Optional<ExternalResult> forPuzzle(String puzzleId);
}