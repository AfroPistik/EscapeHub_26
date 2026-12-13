
package com.team.mission.api;

import com.team.mission.api.SequenceAndCollaborativePuzzleEvaluator.CollaborativeProgress;
import com.team.mission.model.Puzzle;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SequenceAndCollaborativePuzzleTest {

    private final SequenceAndCollaborativePuzzleEvaluator evaluator =
            new SequenceAndCollaborativePuzzleEvaluator();

    private Puzzle sequencePuzzle() {
        return new Puzzle(
                "puzzle-seq-library-objects",
                "Άνοιξε τα αντικείμενα του γραφείου με τη σωστή σειρά.",
                "CANDLESTICK->DIARY->MUSIC_BOX->HIDDEN_DRAWER",
                "SEQUENCE",
                Set.of()
        );
    }

    private Puzzle collaborativePuzzle() {
        return new Puzzle(
                "puzzle-collab-cipher-lock",
                "Δύο μέλη βρίσκουν διαφορετικά κομμάτια κωδικού.",
                "1816-MS",
                "COLLABORATIVE",
                Set.of("puzzle-seq-library-objects")
        );
    }

    @Test
    void jsonResourceContainsValidSequenceAndCollaborativePuzzles() throws Exception {
        try (InputStream is = getClass().getClassLoader()
                .getResourceAsStream("puzzles/sequence-collab-puzzles.json")) {
            assertNotNull(is, "JSON file puzzles/sequence-collab-puzzles.json must exist");
            String json = new String(is.readAllBytes(), StandardCharsets.UTF_8);

            assertTrue(json.contains("\"id\": \"puzzle-seq-library-objects\""));
            assertTrue(json.contains("\"puzzleType\": \"SEQUENCE\""));
            assertTrue(json.contains("\"solution\": \"CANDLESTICK->DIARY->MUSIC_BOX->HIDDEN_DRAWER\""));

            assertTrue(json.contains("\"id\": \"puzzle-collab-cipher-lock\""));
            assertTrue(json.contains("\"puzzleType\": \"COLLABORATIVE\""));
            assertTrue(json.contains("\"solution\": \"1816-MS\""));
        }
    }

    @Test
    void sequencePuzzleSucceedsOnlyWhenStepsMatchExactOrder() {
        Puzzle seq = sequencePuzzle();

        assertTrue(evaluator.evaluateSequence(
                seq,
                List.of("CANDLESTICK", "DIARY", "MUSIC_BOX", "HIDDEN_DRAWER"),
                Set.of()
        ));

        assertFalse(evaluator.evaluateSequence(
                seq,
                List.of("DIARY", "CANDLESTICK", "MUSIC_BOX", "HIDDEN_DRAWER"),
                Set.of()
        ));
    }

    @Test
    void collaborativePuzzleRecordsContributorsAndRequiresTwoDifferentMembers() {
        Puzzle collab = collaborativePuzzle();
        CollaborativeProgress progress = new CollaborativeProgress();

        progress.recordContribution("player-1", "PART_A", "1816");
        assertEquals("player-1", progress.getContributorForPart("PART_A"));

        assertThrows(IllegalArgumentException.class, () ->
                progress.recordContribution("player-1", "PART_B", "MS")
        );

        progress.recordContribution("player-2", "PART_B", "MS");
        assertEquals("player-2", progress.getContributorForPart("PART_B"));

        assertFalse(evaluator.evaluateCollaborative(
                collab, progress, List.of("PART_A", "PART_B"), Set.of()
        ));

        assertTrue(evaluator.evaluateCollaborative(
                collab, progress, List.of("PART_A", "PART_B"), Set.of("puzzle-seq-library-objects")
        ));
    }

    @Test
    void collaborativePuzzleFailsWhenCombinedAnswerIsWrong() {
        Puzzle collab = collaborativePuzzle();
        CollaborativeProgress progress = new CollaborativeProgress();

        progress.recordContribution("player-1", "PART_A", "1816");
        progress.recordContribution("player-2", "PART_B", "XX");

        assertFalse(evaluator.evaluateCollaborative(
                collab, progress, List.of("PART_A", "PART_B"), Set.of("puzzle-seq-library-objects")
        ));
    }
}

