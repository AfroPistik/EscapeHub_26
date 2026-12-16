package com.team.puzzle;

/** Αποθήκευση του πόσα βήματα μιας ακολουθίας έχουν ολοκληρωθεί σε μια session. */
public interface SequenceProgressStore {

    /**
     * Επιστρέφει τα ολοκληρωμένα βήματα (0 αν δεν έχει αρχίσει) και κλειδώνει την εγγραφή
     * μέχρι το τέλος του transaction, ώστε δύο μέλη να μη γράφουν ταυτόχρονα.
     */
    int lockCompletedSteps(long sessionId, String puzzleId);

    /** Γράφει τα ολοκληρωμένα βήματα. Καλείται μετά το {@link #lockCompletedSteps}. */
    void saveCompletedSteps(long sessionId, String puzzleId, int completedSteps);
}

