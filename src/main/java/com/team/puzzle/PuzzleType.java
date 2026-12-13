package com.team.puzzle;

import java.util.Map;

/**
 * Κοινή διεπαφή για κάθε τύπο γρίφου (text-answer, external-lookup κ.λπ.).
 * Ο υπόλοιπος κώδικας εξαρτάται μόνο από αυτήν, οπότε ένας νέος τύπος προστίθεται
 * με μια νέα κλάση {@code @Component} χωρίς αλλαγές στον υπάρχοντα κώδικα:
 * το {@link PuzzleTypeRegistry} τον βρίσκει μόνο του.
 */
public interface PuzzleType {

    /** Μοναδικό όνομα του τύπου, π.χ. "text-answer" ή "external-lookup". */
    String name();

    /**
     * Αξιολογεί μια απάντηση.
     *
     * @param puzzleConfig οι ρυθμίσεις του γρίφου όπως ορίζονται στα δεδομένα της αποστολής
     * @param answer       η απάντηση του παίκτη (μπορεί να είναι null)
     * @param context      το περιβάλλον της υποβολής
     * @return SOLVED, WRONG ή PENDING· ποτέ null
     * @throws IllegalArgumentException αν οι ρυθμίσεις του γρίφου είναι άκυρες (σφάλμα δεδομένων, όχι λάθος παίκτη)
     */
    PuzzleResult evaluate(Map<String, Object> puzzleConfig, String answer, PuzzleContext context);
}



