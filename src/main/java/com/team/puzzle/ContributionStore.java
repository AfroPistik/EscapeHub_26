package com.team.puzzle;

import java.util.Map;

/** Αποθηκεύει τις συνεισφορές των παικτών σε collaborative γρίφους, ανά session και γρίφο. */
public interface ContributionStore {

    /** Η συνεισφορά ενός παίκτη: ποιος και τι τιμή έδωσε. */
    record Contribution(long userId, String value) {
    }

    /**
     * Καταγράφει τη συνεισφορά και επιστρέφει αντίγραφο όλων των μερών (κλειδί: κανονικοποιημένο id μέρους).
     * Ο ίδιος παίκτης μπορεί να ξαναστείλει το ΙΔΙΟ μέρος (αντικαθιστά την τιμή).
     *
     * @throws IllegalStateException αν ο παίκτης έχει ήδη συνεισφέρει σε ΑΛΛΟ μέρος του γρίφου
     */
    Map<String, Contribution> record(long sessionId, String puzzleId, long userId, String partId, String value);
}
