
package com.team.puzzle;

import com.team.external.ExternalResult;
import java.util.Optional;

/**
 * Δίνει το snapshot (αποθηκευμένη απάντηση εξωτερικής πηγής) ενός γρίφου.
 * Προσωρινή διεπαφή μέχρι να παραδοθεί το E5-S6 (Squad 3): τότε αρκεί να τη
 * δηλώσει η νέα υλοποίηση και ο {@link ExternalLookupPuzzleType} δεν αλλάζει.
 */
@FunctionalInterface
public interface SnapshotProvider {

    /** Το snapshot του γρίφου, ή κενό αν δεν υπάρχει. */
    
    Optional<ExternalResult> forPuzzle(String puzzleId);
}

