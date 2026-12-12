package com.team.mission.api;

import com.team.mission.model.Puzzle;
import com.team.puzzle.PuzzleContext;
import com.team.puzzle.PuzzleResult;
import com.team.puzzle.PuzzleType;
import com.team.puzzle.PuzzleTypeRegistry;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Αξιολογεί μια υποβολή απάντησης: έλεγχος προαπαιτουμένων και μετά ο τύπος του γρίφου από το registry. */
@Component
public class PuzzleAnswerService {

    private final PuzzleTypeRegistry puzzleTypes;

    public PuzzleAnswerService(PuzzleTypeRegistry puzzleTypes) {
        this.puzzleTypes = puzzleTypes;
    }

    /**
     * @return SOLVED, WRONG ή PENDING. Αν δεν έχουν λυθεί τα προαπαιτούμενα, WRONG
     *         (όπως έκανε ο παλιός evaluator).
     * @throws IllegalStateException    άγνωστος τύπος γρίφου (σφάλμα δεδομένων αποστολής)
     * @throws IllegalArgumentException άκυρο config του γρίφου (σφάλμα δεδομένων αποστολής)
     */
    public PuzzleResult evaluate(long sessionId, long userId, Puzzle puzzle,
                                 SubmitAnswer action, Set<String> solvedPuzzleIds) {
        Objects.requireNonNull(puzzle, "puzzle");
        Objects.requireNonNull(action, "action");

        Set<String> solved = solvedPuzzleIds == null ? Set.of() : solvedPuzzleIds;
        Set<String> prerequisites = puzzle.prerequisitePuzzleIds() == null
                ? Set.of() : puzzle.prerequisitePuzzleIds();
        if (!solved.containsAll(prerequisites)) {
            return PuzzleResult.WRONG;
        }

        PuzzleType type = puzzleTypes.find(puzzle.puzzleType())
                .orElseThrow(() -> new IllegalStateException(
                        "Mission data references unknown puzzle type: " + puzzle.puzzleType()));

        return type.evaluate(configOf(puzzle), action.answer(),
                new PuzzleContext(sessionId, userId, action.puzzleId()));
    }

    /** Ρύθμιση για το registry: το puzzleConfig του γρίφου, και το solution αν λείπει από αυτό. */
    private static Map<String, Object> configOf(Puzzle puzzle) {
        Map<String, Object> config = new HashMap<>();
        if (puzzle.puzzleConfig() != null) {          // ΥΠΟΘΕΣΗ: το Puzzle έχει puzzleConfig()
            config.putAll(puzzle.puzzleConfig());
        }
        if (!config.containsKey("solution") && puzzle.solution() != null) {
            config.put("solution", puzzle.solution());
        }
        return config;
    }
}
