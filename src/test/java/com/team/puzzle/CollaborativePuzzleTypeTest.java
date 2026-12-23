package com.team.puzzle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import com.team.puzzle.CollaborativeContributionStore.Contribution;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CollaborativePuzzleTypeTest {

    /** Ψεύτικη αποθήκευση στη μνήμη, ώστε το test να μη χρειάζεται βάση. */
    private static final class InMemoryStore implements CollaborativeContributionStore {
        private final Map<String, Map<String, Contribution>> data = new HashMap<>();

        private Map<String, Contribution> of(long sessionId, String puzzleId) {
            return data.computeIfAbsent(sessionId + ":" + puzzleId, key -> new LinkedHashMap<>());
        }

        @Override
        public Map<String, Contribution> lockContributions(long sessionId, String puzzleId) {
            return contributions(sessionId, puzzleId);
        }

        @Override
        public Map<String, Contribution> contributions(long sessionId, String puzzleId) {
            return new LinkedHashMap<>(of(sessionId, puzzleId));
        }

        @Override
        public void saveContribution(long sessionId, String puzzleId, String partId, long userId, String piece) {
            of(sessionId, puzzleId).put(partId, new Contribution(userId, piece));
        }
    }

    private static final Map<String, Object> CONFIG = Map.of("solution", "1816-MS");
    private static final long ALICE = 10L;
    private static final long BOB = 20L;

    private final InMemoryStore store = new InMemoryStore();
    private final CollaborativePuzzleType type = new CollaborativePuzzleType(store);

    private PuzzleResult submit(long userId, String answer) {
        return type.evaluate(CONFIG, answer, new PuzzleContext(1L, userId, "p-collab"));
    }

    private Map<String, Contribution> saved() {
        return store.contributions(1L, "p-collab");
    }

    @Test
    void twoDifferentUsers_solveThePuzzle() {
        assertEquals(PuzzleResult.PENDING, submit(ALICE, "PART_A:1816"));
        assertEquals(PuzzleResult.SOLVED, submit(BOB, " part_b : ms "));
    }

    @Test
    void sameUserTwice_isNotEnough_andTheFailedAttemptIsNotSaved() {
        assertEquals(PuzzleResult.PENDING, submit(ALICE, "PART_A:1816"));

        ConflictException error = assertThrows(ConflictException.class, () -> submit(ALICE, "PART_B:MS"));

        assertEquals(ErrorCode.ALREADY_CONTRIBUTED, error.getCode());
        assertEquals(1, saved().size());
        // Ο συνεργάτης μπορεί ακόμα να λύσει τον γρίφο.
        assertEquals(PuzzleResult.SOLVED, submit(BOB, "PART_B:MS"));
    }

    @Test
    void sameUserSamePartAgain_isHarmless() {
        assertEquals(PuzzleResult.PENDING, submit(ALICE, "PART_A:1816"));
        assertEquals(PuzzleResult.PENDING, submit(ALICE, "PART_A:1816"));
        assertEquals(1, saved().size());
    }

    @Test
    void partTakenByTeammate_isRejected() {
        submit(ALICE, "PART_A:1816");

        ConflictException error = assertThrows(ConflictException.class, () -> submit(BOB, "PART_A:1816"));

        assertEquals(ErrorCode.PART_ALREADY_TAKEN, error.getCode());
    }

    @Test
    void wrongPiece_isWrong_andNotSaved() {
        assertEquals(PuzzleResult.WRONG, submit(ALICE, "PART_A:1818"));
        assertTrue(saved().isEmpty());
    }

    @Test
    void malformedAnswer_isWrong() {
        assertEquals(PuzzleResult.WRONG, submit(ALICE, null));
        assertEquals(PuzzleResult.WRONG, submit(ALICE, ""));
        assertEquals(PuzzleResult.WRONG, submit(ALICE, "1816"));
        assertEquals(PuzzleResult.WRONG, submit(ALICE, "PART_Z:1816"));
        assertTrue(saved().isEmpty());
    }

    @Test
    void partIds_followTheOrderOfThePieces() {
        assertEquals(List.of("PART_A", "PART_B"), CollaborativePuzzleType.partIdsOf(CONFIG));
    }

    @Test
    void invalidConfig_isADataError() {
        assertThrows(IllegalArgumentException.class, () -> CollaborativePuzzleType.piecesOf(Map.of("solution", "1816")));
        assertThrows(IllegalArgumentException.class, () -> CollaborativePuzzleType.piecesOf(Map.of("solution", "1816--MS")));
        assertThrows(IllegalArgumentException.class, () -> CollaborativePuzzleType.piecesOf(Map.of()));
    }
}
