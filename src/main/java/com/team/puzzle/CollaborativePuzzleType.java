package com.team.puzzle;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Συνεργατικός γρίφος: κάθε παίκτης δίνει ένα διαφορετικό μέρος της λύσης.
 *
 * <p>Ρύθμιση (puzzleConfig): {@code "solution"} (κείμενο, τα μέρη ενωμένα με "-" με τη σειρά του
 * partOrder) και {@code "partOrder"} (λίστα τουλάχιστον δύο διαφορετικών ονομάτων μερών).
 * Η απάντηση έχει τη μορφή {@code ΜΕΡΟΣ:τιμή}, π.χ. {@code A:xyz}.</p>
 *
 * <p>Αποτέλεσμα: WRONG αν η μορφή ή το μέρος είναι άκυρα ή ο παίκτης έχει ήδη δώσει άλλο μέρος·
 * PENDING όσο λείπουν μέρη· όταν υπάρχουν όλα, SOLVED ή WRONG ανάλογα με τη λύση.
 * Η κατάσταση κρατιέται στο {@link ContributionStore}, ποτέ σε πεδίο αυτής της κλάσης.</p>
 */
@Component
public class CollaborativePuzzleType implements PuzzleType {

    public static final String NAME = "collaborative";
    public static final String SOLUTION_KEY = "solution";
    public static final String PART_ORDER_KEY = "partOrder";

    private final ContributionStore contributions;

    public CollaborativePuzzleType(ContributionStore contributions) {
        this.contributions = contributions;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public PuzzleResult evaluate(Map<String, Object> puzzleConfig, String answer, PuzzleContext context) {
        String solution = solutionOf(puzzleConfig);
        List<String> partOrder = partOrderOf(puzzleConfig);
        if (answer == null) {
            return PuzzleResult.WRONG;
        }
        int colon = answer.indexOf(':');
        if (colon < 0) {
            return PuzzleResult.WRONG;
        }
        String part = AnswerNormalizer.normalize(answer.substring(0, colon));
        String value = answer.substring(colon + 1).strip();
        if (!partOrder.contains(part) || value.isEmpty()) {
            return PuzzleResult.WRONG;
        }

        Map<String, ContributionStore.Contribution> parts;
        try {
            parts = contributions.record(context.sessionId(), context.puzzleId(), context.userId(), part, value);
        } catch (IllegalStateException e) {
            return PuzzleResult.WRONG;
        }
        if (!parts.keySet().containsAll(partOrder)) {
            return PuzzleResult.PENDING;
        }
        String combined = partOrder.stream()
                .map(p -> AnswerNormalizer.normalize(parts.get(p).value()))
                .collect(Collectors.joining("-"));
        return combined.equals(AnswerNormalizer.normalize(solution)) ? PuzzleResult.SOLVED : PuzzleResult.WRONG;
    }

    private static String solutionOf(Map<String, Object> puzzleConfig) {
        if (puzzleConfig == null || !(puzzleConfig.get(SOLUTION_KEY) instanceof String solution)
                || solution.isBlank()) {
            throw new IllegalArgumentException(
                    "Puzzle type '" + NAME + "' requires a non-blank text config '" + SOLUTION_KEY + "'");
        }
        return solution.strip();
    }

    private static List<String> partOrderOf(Map<String, Object> puzzleConfig) {
        if (puzzleConfig == null || !(puzzleConfig.get(PART_ORDER_KEY) instanceof List<?> raw)
                || !raw.stream().allMatch(p -> p instanceof String s && !s.isBlank())) {
            throw invalidPartOrder();
        }
        List<String> parts = raw.stream().map(p -> AnswerNormalizer.normalize((String) p)).toList();
        if (parts.size() < 2 || parts.stream().distinct().count() != parts.size()) {
            throw invalidPartOrder();
        }
        return parts;
    }

    private static IllegalArgumentException invalidPartOrder() {
        return new IllegalArgumentException("Puzzle type '" + NAME + "' requires '" + PART_ORDER_KEY
                + "' with at least two distinct non-blank part names");
    }
}
