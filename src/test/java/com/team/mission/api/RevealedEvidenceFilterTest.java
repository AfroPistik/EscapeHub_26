
package com.team.mission.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Status;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RevealedEvidenceFilterTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private MissionDefinition sampleDefinition() {
        Evidence publicLetter = new Evidence(
                "ev-letter",
                "Letter 1816",
                true,
                "TEXT",
                null,
                "Public letter text"
        );
        Evidence hiddenNote = new Evidence(
                "ev-secret-note",
                "Hidden Margin Note",
                false,
                "TEXT",
                null,
                "SECRET_SOLUTION_GENEVA_1816"
        );
        RevealWhen rule = new RevealWhen("rule-1", "ev-secret-note", "puzzle-1");

        return new MissionDefinition(
                "mission-1",
                "Villa Diodati",
                "Test mission",
                Set.of(publicLetter, hiddenNote),
                Set.of(),
                Set.of(),
                Set.of(rule),
                Set.of(),
                Set.of("ev-letter")
        );
    }

    @Test
    void hidesSecretEvidenceUntilConditionIsMet() {
        MissionDefinition definition = sampleDefinition();
        MissionState initialState = new MissionState(
                Set.of("ev-letter"),
                Set.of(),
                Set.of(),
                Status.ACTIVE
        );

        List<Evidence> revealed = RevealedEvidenceFilter.filterRevealed(definition, initialState);

        assertEquals(1, revealed.size());
        assertEquals("ev-letter", revealed.get(0).id());
    }

    @Test
    void blocksSecretEvidenceEvenIfIdPresentWhenPuzzleUnsolved() {
        MissionDefinition definition = sampleDefinition();
        MissionState prematureState = new MissionState(
                Set.of("ev-letter", "ev-secret-note"),
                Set.of(),
                Set.of(),
                Status.ACTIVE
        );

        List<Evidence> revealed = RevealedEvidenceFilter.filterRevealed(definition, prematureState);

        assertEquals(1, revealed.size());
        assertEquals("ev-letter", revealed.get(0).id());
    }

    @Test
    void unlocksSecretEvidenceWhenAnyAlternativePathPuzzleIsSolved() {
        Evidence hiddenNote = new Evidence(
                "ev-secret-note",
                "Hidden Margin Note",
                false,
                "TEXT",
                null,
                "SECRET_SOLUTION_GENEVA_1816"
        );
        RevealWhen pathA = new RevealWhen("rule-1", "ev-secret-note", "puzzle-a");
        RevealWhen pathB = new RevealWhen("rule-2", "ev-secret-note", "puzzle-b");

        MissionDefinition nonLinearDefinition = new MissionDefinition(
                "mission-1",
                "Villa Diodati",
                "Non-linear test",
                Set.of(hiddenNote),
                Set.of(),
                Set.of(),
                Set.of(pathA, pathB),
                Set.of(),
                Set.of()
        );

        MissionState solvedViaPathB = new MissionState(
                Set.of("ev-secret-note"),
                Set.of(),
                Set.of("puzzle-b"),
                Status.ACTIVE
        );

        List<Evidence> revealed = RevealedEvidenceFilter.filterRevealed(nonLinearDefinition, solvedViaPathB);

        assertEquals(1, revealed.size());
        assertEquals("ev-secret-note", revealed.get(0).id());
    }

    @Test
    void serializedJsonDoesNotLeakSecretContentBeforeRevealAndIncludesItAfter() throws Exception {
        MissionDefinition definition = sampleDefinition();
        MissionState beforeSolve = new MissionState(
                Set.of("ev-letter"),
                Set.of(),
                Set.of(),
                Status.ACTIVE
        );

        String jsonBefore = objectMapper.writeValueAsString(
                RevealedEvidenceFilter.filterRevealed(definition, beforeSolve)
        );
        assertFalse(jsonBefore.contains("ev-secret-note"));
        assertFalse(jsonBefore.contains("SECRET_SOLUTION_GENEVA_1816"));
        assertTrue(jsonBefore.contains("Public letter text"));

        MissionState afterSolve = new MissionState(
                Set.of("ev-letter", "ev-secret-note"),
                Set.of(),
                Set.of("puzzle-1"),
                Status.ACTIVE
        );

        String jsonAfter = objectMapper.writeValueAsString(
                RevealedEvidenceFilter.filterRevealed(definition, afterSolve)
        );
        assertTrue(jsonAfter.contains("ev-secret-note"));
        assertTrue(jsonAfter.contains("SECRET_SOLUTION_GENEVA_1816"));
    }

    @Test
    void throwsWhenArgumentsAreNull() {
        MissionDefinition definition = sampleDefinition();
        MissionState state = new MissionState(Set.of(), Set.of(), Set.of(), Status.ACTIVE);

        assertThrows(NullPointerException.class, () -> RevealedEvidenceFilter.filterRevealed(null, state));
        assertThrows(NullPointerException.class, () -> RevealedEvidenceFilter.filterRevealed(definition, null));
    }
}

