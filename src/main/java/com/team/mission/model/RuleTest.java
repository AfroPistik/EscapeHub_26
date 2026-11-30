package com.team.mission.model;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RuleTest {

    @Test
    void testRequiresAllIdentifiesMissingEvidence() {
        var rule = new RequiresAll(
                "rule-final",
                "stage-final",
                Set.of("ev-note-1", "ev-book-secret", "ev-astronomer")
        );

        var currentRevealed = Set.of("ev-note-1");

        assertThat(rule.missingEvidence(currentRevealed))
                .containsExactlyInAnyOrder("ev-book-secret", "ev-astronomer");
    }

    @Test
    void testRevealWhenCreation() {
        var rule = new RevealWhen("rule-reveal-book", "ev-book-secret", "puzzle-book-lookup");

        assertThat(rule.targetEvidenceId()).isEqualTo("ev-book-secret");
        assertThat(rule.conditionPuzzleId()).isEqualTo("puzzle-book-lookup");
    }
}