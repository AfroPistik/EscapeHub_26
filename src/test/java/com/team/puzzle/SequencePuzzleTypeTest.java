package com.team.puzzle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SequencePuzzleTypeTest {

    /** Ψεύτικη αποθήκευση στη μνήμη, ώστε το test να μη χρειάζεται βάση. */
    private static final class InMemoryStore implements SequenceProgressStore {
        private final Map<String, Integer> steps = new HashMap<>();

        @Override
        public int lockCompletedSteps(long sessionId, String puzzleId) {
            return steps.getOrDefault(sessionId + ":" + puzzleId, 0);
        }

        @Override
        public void saveCompletedSteps(long sessionId, String puzzleId, int completedSteps) {
            steps.put(sessionId + ":" + puzzleId, completedSteps);
        }
    }

    private static final Map<String, Object> CONFIG = Map.of("solution", "A->B->C");
    private static final PuzzleContext CONTEXT = new PuzzleContext(1L, 10L, "p-seq");

    private final InMemoryStore store = new InMemoryStore();
    private final SequencePuzzleType type = new SequencePuzzleType(store);

    private PuzzleResult submit(String step) {
        return type.evaluate(CONFIG, step, CONTEXT);
    }

    private int progress() {
        return store.lockCompletedSteps(1L, "p-seq");
    }

    @Test
    void correctOrder_solvesThePuzzle() {
        assertEquals(PuzzleResult.PENDING, submit("A"));
        assertEquals(PuzzleResult.PENDING, submit(" b "));
        assertEquals(PuzzleResult.SOLVED, submit("C"));
    }

    @Test
    void partialOrder_keepsProgress_andStaysPending() {
        submit("A");
        assertEquals(PuzzleResult.PENDING, submit("B"));
        assertEquals(2, progress());
    }

    @Test
    void wrongStep_resetsProgress() {
        submit("A");
        assertEquals(PuzzleResult.WRONG, submit("C"));
        assertEquals(0, progress());
        // Μετά την επαναφορά το B δεν αρκεί: πρέπει να αρχίσει πάλι από το A.
        assertEquals(PuzzleResult.WRONG, submit("B"));
        assertEquals(PuzzleResult.PENDING, submit("A"));
    }

    @Test
    void wholeSolutionInOneSubmission_isWrong() {
        assertEquals(PuzzleResult.WRONG, submit("A->B->C"));
    }

    @Test
    void nullAnswer_isWrong() {
        assertEquals(PuzzleResult.WRONG, submit(null));
    }

    @Test
    void progressIsSeparatePerSession() {
        submit("A");
        PuzzleContext otherSession = new PuzzleContext(2L, 10L, "p-seq");
        assertEquals(PuzzleResult.WRONG, type.evaluate(CONFIG, "B", otherSession));
        assertEquals(1, progress());
    }

    @Test
    void invalidConfig_isADataError() {
        assertThrows(IllegalArgumentException.class, () -> type.evaluate(Map.of(), "A", CONTEXT));
        assertThrows(IllegalArgumentException.class,
                () -> type.evaluate(Map.of("solution", "A"), "A", CONTEXT));
        assertThrows(IllegalArgumentException.class,
                () -> type.evaluate(Map.of("solution", "A->->C"), "A", CONTEXT));
    }
}



