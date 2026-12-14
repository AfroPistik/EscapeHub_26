package com.team.puzzle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PuzzleTypeRegistryTest {

    private final PuzzleType textAnswer = new TextAnswerPuzzleType();
    private final PuzzleType externalLookup = new FakePuzzleType("external-lookup", PuzzleResult.PENDING);

    @Test
    void findsTypeByNameIgnoringCase() {
        PuzzleTypeRegistry registry = new PuzzleTypeRegistry(List.of(textAnswer, externalLookup));
        assertSame(textAnswer, registry.get("Text-Answer"));
        assertSame(externalLookup, registry.find(" external-lookup ").orElseThrow());
    }

    @Test
    void unknownNameThrowsOnGet() {
        PuzzleTypeRegistry registry = new PuzzleTypeRegistry(List.of(textAnswer));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> registry.get("nope"));
        assertTrue(e.getMessage().contains("nope"));
    }

    @Test
    void findWithNullOrUnknownNameIsEmpty() {
        PuzzleTypeRegistry registry = new PuzzleTypeRegistry(List.of(textAnswer));
        assertTrue(registry.find(null).isEmpty());
        assertTrue(registry.find("nope").isEmpty());
    }

    @Test
    void namesAreSorted() {
        PuzzleTypeRegistry registry = new PuzzleTypeRegistry(List.of(textAnswer, externalLookup));
        assertEquals(Set.of("text-answer", "external-lookup"), registry.names());
        assertEquals(List.of("external-lookup", "text-answer"), List.copyOf(registry.names()));
    }

    @Test
    void duplicateNamesStopTheApplication() {
        List<PuzzleType> duplicates = List.of(textAnswer, new FakePuzzleType("TEXT-ANSWER", PuzzleResult.WRONG));
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> new PuzzleTypeRegistry(duplicates));
        assertTrue(e.getMessage().contains("text-answer"));
    }

    @Test
    void typeWithoutNameStopsTheApplication() {
        List<PuzzleType> unnamed = List.of(new FakePuzzleType(" ", PuzzleResult.WRONG));
        assertThrows(IllegalStateException.class, () -> new PuzzleTypeRegistry(unnamed));
    }

    @Test
    void registryWorksWithNoTypes() {
        PuzzleTypeRegistry registry = new PuzzleTypeRegistry(List.<PuzzleType>of());
        assertTrue(registry.names().isEmpty());
    }

    @Test
    void newTypeWorksWithoutChangingExistingCode() {
        PuzzleTypeRegistry registry = new PuzzleTypeRegistry(List.of(textAnswer, externalLookup));
        PuzzleContext context = new PuzzleContext(1L, 2L, "p1");
        assertEquals(PuzzleResult.PENDING,
                registry.get("external-lookup").evaluate(Map.of(), "x", context));
        assertEquals(PuzzleResult.SOLVED,
                registry.get("text-answer").evaluate(Map.of("solution", "a"), "A", context));
    }

    private record FakePuzzleType(String name, PuzzleResult result) implements PuzzleType {
        @Override
        public PuzzleResult evaluate(Map<String, Object> puzzleConfig, String answer, PuzzleContext context) {
            return result;
        }
    }
}


