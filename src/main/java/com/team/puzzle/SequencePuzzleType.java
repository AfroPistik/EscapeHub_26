package com.team.puzzle;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Γρίφος διαδοχικών ενεργειών (E6-S3): κάθε υποβολή είναι ΕΝΑ βήμα.
 *
 * <p>Ρύθμιση (puzzleConfig): {@code "solution"} με τα βήματα χωρισμένα με "-&gt;",
 * π.χ. {@code "A->B->C"} (τουλάχιστον 2 βήματα).</p>
 *
 * <p>Σωστό ενδιάμεσο βήμα: PENDING. Σωστό τελευταίο βήμα: SOLVED.
 * Λάθος βήμα: WRONG και η ακολουθία ξεκινά ξανά από την αρχή.
 * Η σύγκριση αγνοεί κενά στις άκρες και διάκριση πεζών/κεφαλαίων.</p>
 */
@Component
public class SequencePuzzleType implements PuzzleType {

    public static final String NAME = "sequence";
    public static final String SOLUTION_KEY = "solution";
    private static final String SEPARATOR = "->";

    private final SequenceProgressStore store;

    public SequencePuzzleType(SequenceProgressStore store) {
        this.store = store;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public PuzzleResult evaluate(Map<String, Object> puzzleConfig, String answer, PuzzleContext context) {
        List<String> steps = stepsOf(puzzleConfig);
        int completed = store.lockCompletedSteps(context.sessionId(), context.puzzleId());
        // Αν άλλαξαν τα δεδομένα και η παλιά πρόοδος δεν χωράει πια, ξεκινάμε από την αρχή.
        if (completed >= steps.size()) {
            completed = 0;
        }

        if (answer == null || !steps.get(completed).equalsIgnoreCase(answer.strip())) {
            store.saveCompletedSteps(context.sessionId(), context.puzzleId(), 0);
            return PuzzleResult.WRONG;
        }

        completed++;
        store.saveCompletedSteps(context.sessionId(), context.puzzleId(), completed);
        return completed == steps.size() ? PuzzleResult.SOLVED : PuzzleResult.PENDING;
    }

    /** Τα βήματα της λύσης με τη σειρά τους. IllegalArgumentException αν τα δεδομένα είναι άκυρα. */
    public static List<String> stepsOf(Map<String, Object> puzzleConfig) {
        if (puzzleConfig == null || !(puzzleConfig.get(SOLUTION_KEY) instanceof String solution)) {
            throw invalidConfig();
        }
        List<String> steps = Arrays.stream(solution.split(SEPARATOR, -1))
                .map(String::strip)
                .toList();
        if (steps.size() < 2 || steps.stream().anyMatch(String::isEmpty)) {
            throw invalidConfig();
        }
        return steps;
    }

    private static IllegalArgumentException invalidConfig() {
        return new IllegalArgumentException("Puzzle type '" + NAME + "' requires a text config '"
                + SOLUTION_KEY + "' with at least two steps separated by '" + SEPARATOR + "'");
    }
}


