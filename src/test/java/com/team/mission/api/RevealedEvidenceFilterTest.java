
package com.team.mission.api;

import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Status;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RevealedEvidenceFilterTest {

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
    void serializedJsonDoesNotLeakSecretContentBeforeRevealAndIncludesItAfter() {
        MissionDefinition definition = sampleDefinition();
        MissionState beforeSolve = new MissionState(
                Set.of("ev-letter"),
                Set.of(),
                Set.of(),
                Status.ACTIVE
        );

        String jsonBefore = toJson(RevealedEvidenceFilter.filterRevealed(definition, beforeSolve));
        assertFalse(jsonBefore.contains("ev-secret-note"));
        assertFalse(jsonBefore.contains("SECRET_SOLUTION_GENEVA_1816"));
        assertTrue(jsonBefore.contains("Public letter text"));

        MissionState afterSolve = new MissionState(
                Set.of("ev-letter", "ev-secret-note"),
                Set.of(),
                Set.of("puzzle-1"),
                Status.ACTIVE
        );

        String jsonAfter = toJson(RevealedEvidenceFilter.filterRevealed(definition, afterSolve));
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

    private static String toJson(List<Evidence> evidences) {
        return evidences.stream()
                .map(e -> String.format(
                        "{\"id\":\"%s\",\"title\":\"%s\",\"initiallyRevealed\":%b,\"content\":\"%s\"}",
                        e.id(), e.title(), e.initiallyRevealed(), e.content()
                ))
                .collect(Collectors.joining(",", "[", "]"));
    }
}

