package com.team.puzzle;

import java.util.Objects;

/**
 * Το περιβάλλον μέσα στο οποίο αξιολογείται μια απάντηση: ποια session, ποιος παίκτης
 * και ποιος γρίφος. Οι τύποι που χρειάζονται περισσότερα (π.χ. ιστορικό βημάτων ή
 * συνεισφορές άλλων μελών) θα προσθέσουν πεδία εδώ στα επόμενα issues (E7).
 *
 * @param sessionId η session της αποστολής
 * @param userId    ο χρήστης που υποβάλλει την απάντηση
 * @param puzzleId  ο γρίφος που αξιολογείται
 */
public record PuzzleContext(long sessionId, long userId, String puzzleId) {

    public PuzzleContext {
        Objects.requireNonNull(puzzleId, "puzzleId");
    }
}


