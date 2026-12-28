package com.team.puzzle;

import java.util.Map;

/** Αποθήκευση των συνεισφορών των μελών σε γρίφους συνεργασίας (E6-S4). */
public interface CollaborativeContributionStore {

    /** Ένα κομμάτι που έδωσε ένας χρήστης. */
    record Contribution(long userId, String piece) {
    }

    /**
     * Κλειδώνει τον γρίφο της session μέχρι το τέλος του transaction και επιστρέφει τις
     * συνεισφορές (partId → συνεισφορά), ώστε δύο μέλη να μη γράφουν ταυτόχρονα.
     */
    Map<String, Contribution> lockContributions(long sessionId, String puzzleId);

    /** Οι συνεισφορές χωρίς κλείδωμα (για εμφάνιση κατάστασης). */
    Map<String, Contribution> contributions(long sessionId, String puzzleId);

    /** Γράφει μια συνεισφορά. Καλείται μετά το {@link #lockContributions}. */
    void saveContribution(long sessionId, String puzzleId, String partId, long userId, String piece);
}

