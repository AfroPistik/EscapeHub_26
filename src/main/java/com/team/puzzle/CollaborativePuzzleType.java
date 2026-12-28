package com.team.puzzle;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import com.team.puzzle.CollaborativeContributionStore.Contribution;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

/**
 * Γρίφος συνεργασίας (E6-S4): κάθε μέλος της ομάδας δίνει ένα διαφορετικό κομμάτι της λύσης,
 * χωρίς να παίζουν την ίδια στιγμή.
 *
 * <p>Ρύθμιση (puzzleConfig): {@code "solution"} με τα κομμάτια χωρισμένα με "-", π.χ. {@code "1816-MS"}
 * (2 έως 26 κομμάτια). Το 1ο κομμάτι είναι το PART_A, το 2ο το PART_B κ.ο.κ.</p>
 *
 * <p>Η απάντηση έχει μορφή {@code "PART_A:1816"} (χωρίς διάκριση πεζών/κεφαλαίων και κενών).
 * Λάθος μορφή, άγνωστο κομμάτι ή λάθος τιμή: WRONG και δεν αποθηκεύεται τίποτα.
 * Ένας χρήστης δίνει ένα μόνο κομμάτι (ConflictException ALREADY_CONTRIBUTED αλλιώς) και ένα
 * κομμάτι που έδωσε άλλος δεν ξαναδίνεται (ConflictException PART_ALREADY_TAKEN).</p>
 */
@Component
public class CollaborativePuzzleType implements PuzzleType {

    public static final String NAME = "collaborative";
    public static final String SOLUTION_KEY = "solution";
    private static final String PIECE_SEPARATOR = "-";
    private static final String PART_PREFIX = "PART_";
    private static final int MAX_PARTS = 26;

    private final CollaborativeContributionStore store;

    public CollaborativePuzzleType(CollaborativeContributionStore store) {
        this.store = store;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public PuzzleResult evaluate(Map<String, Object> puzzleConfig, String answer, PuzzleContext context) {
        List<String> pieces = piecesOf(puzzleConfig);
        List<String> partIds = partIdsOf(puzzleConfig);

        int colon = answer == null ? -1 : answer.indexOf(':');
        if (colon < 0) {
            return PuzzleResult.WRONG;
        }
        String partId = answer.substring(0, colon).strip().toUpperCase(Locale.ROOT);
        String piece = answer.substring(colon + 1).strip();
        int index = partIds.indexOf(partId);
        if (index < 0 || !pieces.get(index).equalsIgnoreCase(piece)) {
            return PuzzleResult.WRONG;
        }

        // Κλειδώνουμε τον γρίφο, ώστε ταυτόχρονες υποβολές να περνούν η μία μετά την άλλη.
        Map<String, Contribution> saved = store.lockContributions(context.sessionId(), context.puzzleId());
        Contribution existing = saved.get(partId);
        if (existing != null) {
            if (existing.userId() != context.userId()) {
                throw new ConflictException(ErrorCode.PART_ALREADY_TAKEN,
                        "This part was already contributed by a teammate");
            }
            // Ο ίδιος χρήστης ξαναστέλνει το ίδιο κομμάτι: δεν αλλάζει τίποτα.
        } else {
            boolean alreadyGaveAnotherPart = saved.values().stream()
                    .anyMatch(contribution -> contribution.userId() == context.userId());
            if (alreadyGaveAnotherPart) {
                throw new ConflictException(ErrorCode.ALREADY_CONTRIBUTED,
                        "You already contributed a part. The other part must come from a teammate");
            }
            store.saveContribution(context.sessionId(), context.puzzleId(), partId,
                    context.userId(), pieces.get(index));
            saved = new LinkedHashMap<>(saved);
            saved.put(partId, new Contribution(context.userId(), pieces.get(index)));
        }

        return CollaborativeRule.isSatisfied(partIds, saved) ? PuzzleResult.SOLVED : PuzzleResult.PENDING;
    }

    /** Τα κομμάτια της λύσης με τη σειρά τους. IllegalArgumentException αν τα δεδομένα είναι άκυρα. */
    public static List<String> piecesOf(Map<String, Object> puzzleConfig) {
        if (puzzleConfig == null || !(puzzleConfig.get(SOLUTION_KEY) instanceof String solution)) {
            throw invalidConfig();
        }
        List<String> pieces = List.of(solution.split(PIECE_SEPARATOR, -1)).stream()
                .map(String::strip)
                .toList();
        if (pieces.size() < 2 || pieces.size() > MAX_PARTS || pieces.stream().anyMatch(String::isEmpty)) {
            throw invalidConfig();
        }
        return pieces;
    }

    /** Τα ids των κομματιών: PART_A, PART_B, ... */
    public static List<String> partIdsOf(Map<String, Object> puzzleConfig) {
        int count = piecesOf(puzzleConfig).size();
        return IntStream.range(0, count).mapToObj(i -> PART_PREFIX + (char) ('A' + i)).toList();
    }

    private static IllegalArgumentException invalidConfig() {
        return new IllegalArgumentException("Puzzle type '" + NAME + "' requires a text config '"
                + SOLUTION_KEY + "' with 2 to " + MAX_PARTS + " non-empty pieces separated by '"
                + PIECE_SEPARATOR + "'");
    }
}

