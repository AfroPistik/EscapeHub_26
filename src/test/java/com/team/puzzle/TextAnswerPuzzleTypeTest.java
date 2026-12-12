package com.team.puzzle;

import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Απλός γρίφος κειμένου: ο παίκτης γράφει μια απάντηση και συγκρίνεται με τη λύση.
 *
 * <p>Ρύθμιση (puzzleConfig): {@code "solution"} (υποχρεωτικό, κείμενο).
 * Η σύγκριση αγνοεί κενά στην αρχή και στο τέλος, διάκριση πεζών/κεφαλαίων, τόνους
 * και τελικό σίγμα· πολλαπλά εσωτερικά κενά θεωρούνται ένα.
 * Δεν επιστρέφει ποτέ PENDING, γιατί η απάντηση κρίνεται αμέσως.</p>
 */
@Component
public class TextAnswerPuzzleType implements PuzzleType {

    public static final String NAME = "text-answer";
    public static final String SOLUTION_KEY = "solution";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public PuzzleResult evaluate(Map<String, Object> puzzleConfig, String answer, PuzzleContext context) {
        String solution = solutionOf(puzzleConfig);
        if (answer == null) {
            return PuzzleResult.WRONG;
        }
        return AnswerNormalizer.normalize(solution).equals(AnswerNormalizer.normalize(answer))
                ? PuzzleResult.SOLVED
                : PuzzleResult.WRONG;
    }

    private static String solutionOf(Map<String, Object> puzzleConfig) {
        if (puzzleConfig == null || !(puzzleConfig.get(SOLUTION_KEY) instanceof String solution)
                || solution.isBlank()) {
            throw new IllegalArgumentException(
                    "Puzzle type '" + NAME + "' requires a non-blank text config '" + SOLUTION_KEY + "'");
        }
        return solution.strip();
    }
}
  




