package com.team.puzzle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.team.external.ExternalEntity;
import com.team.external.ExternalQuery;
import com.team.external.ExternalQueryType;
import com.team.external.ExternalResult;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.team.external.ExternalSourceRegistry;
import com.team.external.MockExternalSource;
import com.team.external.SnapshotFirstResolver;
import com.team.external.SnapshotStore;

class ExternalLookupPuzzleTypeTest {

    private static final Instant RETRIEVED_AT = Instant.parse("2026-12-12T15:40:00Z");
    private static final ExternalQuery QUERY = new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley");

    private static final ExternalEntity PERSON = new ExternalEntity("Q47152", "Mary Shelley", "",
            Map.of("spouse", List.of("Percy Bysshe Shelley")));
    private static final ExternalEntity BOOK = new ExternalEntity("book-1", "Frankenstein", "",
            Map.of("author", List.of("Mary Shelley"), "firstPublishYear", List.of("1818")));

    private final SnapshotStore snapshots = puzzleId -> switch (puzzleId) {
        case "spouse-puzzle" -> Optional.of(new ExternalResult("wikidata", QUERY, List.of(PERSON), RETRIEVED_AT));
        case "book-puzzle" -> Optional.of(new ExternalResult("openlibrary", QUERY, List.of(BOOK), RETRIEVED_AT));
        case "empty-puzzle" -> Optional.of(new ExternalResult("wikidata", QUERY, List.of(), RETRIEVED_AT));
        default -> Optional.empty();
    };

    private final ExternalLookupPuzzleType type = new ExternalLookupPuzzleType(
            new SnapshotFirstResolver(snapshots, new ExternalSourceRegistry(List.of())));
    private final PuzzleContext spouseContext = new PuzzleContext(1L, 2L, "spouse-puzzle");
    private final PuzzleContext bookContext = new PuzzleContext(1L, 2L, "book-puzzle");
    private final Map<String, Object> spouseConfig = Map.of("answerTemplate", "{spouse}");
    private final Map<String, Object> bookConfig = Map.of("answerTemplate", "{author} {firstPublishYear}");

    @Test
    void nameIsExternalLookup() {
        assertEquals("external-lookup", type.name());
    }

    @Test
    void correctAnswerFromSnapshotIsSolved() {
        assertEquals(PuzzleResult.SOLVED, type.evaluate(spouseConfig, "Percy Bysshe Shelley", spouseContext));
    }

    @Test
    void answerIgnoresCaseAndSurroundingSpaces() {
        assertEquals(PuzzleResult.SOLVED, type.evaluate(spouseConfig, "  percy bysshe SHELLEY \n", spouseContext));
    }

    @Test
    void wrongAnswerIsWrong() {
        assertEquals(PuzzleResult.WRONG, type.evaluate(spouseConfig, "Lord Byron", spouseContext));
    }

    @Test
    void nullAnswerIsWrong() {
        assertEquals(PuzzleResult.WRONG, type.evaluate(spouseConfig, null, spouseContext));
    }

    @Test
    void templateCanCombineSeveralProperties() {
        assertEquals(PuzzleResult.SOLVED, type.evaluate(bookConfig, "mary shelley 1818", bookContext));
        assertEquals(PuzzleResult.WRONG, type.evaluate(bookConfig, "Mary Shelley 1831", bookContext));
    }

    @Test
    void missingConfigIsADataError() {
        assertThrows(IllegalArgumentException.class, () -> type.evaluate(null, "x", spouseContext));
        assertThrows(IllegalArgumentException.class, () -> type.evaluate(Map.of(), "x", spouseContext));
    }

    @Test
    void blankTemplateIsADataError() {
        assertThrows(IllegalArgumentException.class,
                () -> type.evaluate(Map.of("answerTemplate", "  "), "x", spouseContext));
    }

    @Test
    void templateWithoutPlaceholderIsADataError() {
        assertThrows(IllegalArgumentException.class,
                () -> type.evaluate(Map.of("answerTemplate", "Percy"), "Percy", spouseContext));
    }

    @Test
    void missingSnapshotIsADataError() {
        assertThrows(IllegalArgumentException.class,
                () -> type.evaluate(spouseConfig, "x", new PuzzleContext(1L, 2L, "unknown-puzzle")));
    }

    @Test
    void snapshotWithoutEntitiesIsADataError() {
        assertThrows(IllegalArgumentException.class,
                () -> type.evaluate(spouseConfig, "x", new PuzzleContext(1L, 2L, "empty-puzzle")));
    }

    @Test
    void missingPropertyInSnapshotIsADataError() {
        assertThrows(IllegalArgumentException.class,
                () -> type.evaluate(Map.of("answerTemplate", "{nothing}"), "x", spouseContext));
    }
    @Test
    void changingTheLiveAnswerDoesNotChangeTheCorrectAnswer() {
        MockExternalSource live = new MockExternalSource("wikidata").respondWith(QUERY, List.of(
                new ExternalEntity("Q47152", "Mary Shelley", "",
                        Map.of("spouse", List.of("Someone Else")))));
        ExternalLookupPuzzleType withLive = new ExternalLookupPuzzleType(
                new SnapshotFirstResolver(snapshots, new ExternalSourceRegistry(List.of(live))));

        assertEquals(PuzzleResult.SOLVED, withLive.evaluate(spouseConfig, "Percy Bysshe Shelley", spouseContext));
        assertEquals(PuzzleResult.WRONG, withLive.evaluate(spouseConfig, "Someone Else", spouseContext));
        assertTrue(live.calls().isEmpty(), "η ζωντανή πηγή δεν καλείται για τη σωστή απάντηση");
    }
}
