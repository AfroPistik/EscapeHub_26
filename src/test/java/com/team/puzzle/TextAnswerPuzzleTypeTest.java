package com.team.puzzle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TextAnswerPuzzleTypeTest {

    private final TextAnswerPuzzleType type = new TextAnswerPuzzleType();
    private final PuzzleContext context = new PuzzleContext(1L, 2L, "p1");
    private final Map<String, Object> config = Map.of("solution", "Frankenstein");

    @Test
    void nameIsTextAnswer() {
        assertEquals("text-answer", type.name());
    }

    @Test
    void correctAnswerIsSolved() {
        assertEquals(PuzzleResult.SOLVED, type.evaluate(config, "Frankenstein", context));
    }

    @Test
    void answerIgnoresCaseAndSurroundingSpaces() {
        assertEquals(PuzzleResult.SOLVED, type.evaluate(config, "  frankenSTEIN \n", context));
    }

    @Test
    void greekAnswerIgnoresCaseAndFinalSigma() {
        Map<String, Object> greek = Map.of("solution", "ΟΔΟΣ");
        assertEquals(PuzzleResult.SOLVED, type.evaluate(greek, "οδος", context));
        assertEquals(PuzzleResult.SOLVED, type.evaluate(greek, "οδοσ", context));
    }

    @Test
    void wrongAnswerIsWrong() {
        assertEquals(PuzzleResult.WRONG, type.evaluate(config, "Dracula", context));
    }

    @Test
    void nullOrBlankAnswerIsWrong() {
        assertEquals(PuzzleResult.WRONG, type.evaluate(config, null, context));
        assertEquals(PuzzleResult.WRONG, type.evaluate(config, "   ", context));
    }

    @Test
    void partialAnswerIsWrong() {
        assertEquals(PuzzleResult.WRONG, type.evaluate(config, "Frank", context));
    }

    @Test
    void missingSolutionInConfigIsInvalidConfig() {
        assertThrows(IllegalArgumentException.class, () -> type.evaluate(Map.of(), "x", context));
        assertThrows(IllegalArgumentException.class, () -> type.evaluate(null, "x", context));
    }

    @Test
    void blankOrNonTextSolutionInConfigIsInvalidConfig() {
        assertThrows(IllegalArgumentException.class, () -> type.evaluate(Map.of("solution", "  "), "x", context));
        assertThrows(IllegalArgumentException.class, () -> type.evaluate(Map.of("solution", 42), "x", context));
        Map<String, Object> withNull = new HashMap<>();
        withNull.put("solution", null);
        assertThrows(IllegalArgumentException.class, () -> type.evaluate(withNull, "x", context));
    }
}




