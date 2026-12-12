package com.team.puzzle;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Γρίφος ακολουθίας: ο παίκτης δίνει τα βήματα με τη σωστή σειρά.
 *
 * <p>Ρύθμιση (puzzleConfig): {@code "solution"} (υποχρεωτικό, κείμενο, π.χ. "A->B->C").
 * Η απάντηση έχει τα βήματα χωρισμένα με {@code ->} ή κόμμα. Κάθε βήμα κανονικοποιείται
 * με {@link AnswerNormalizer}. Κρίνεται αμέσως, άρα δεν επιστρέφει ποτέ PENDING.</p>
 */
@Component
public class SequencePuzzleType implements PuzzleType {

    public static final String NAME = "sequence";
    public static final String SOLUTION_KEY = "solution";

    private static final Pattern SEPARATOR = Pattern.compile("\\s*(?:->|,)\\s*");

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public PuzzleResult evaluate(Map<String, Object> puzzleConfig, String answer, PuzzleContext context) {
        List<String> expected = steps(solutionOf(puzzleConfig));
        if (answer == null || answer.isBlank()) {
            return PuzzleResult.WRONG;
        }
        return expected.equals(steps(answer)) ? PuzzleResult.SOLVED : PuzzleResult.WRONG;
    }

    private static List<String> steps(String text) {
        return Arrays.stream(SEPARATOR.split(text.strip(), -1))
                .map(AnswerNormalizer::normalize)
                .toList();
    }

    private static String solutionOf(Map<String, Object> puzzleConfig) {
        if (puzzleConfig == null || !(puzzleConfig.get(SOLUTION_KEY) instanceof String solution)
                || solution.isBlank()) {
            throw new IllegalArgumentException(
                    "Puzzle type '" + NAME + "' requires a non-blank text config '" + SOLUTION_KEY + "'");
        }
        return solution;
    }
}
