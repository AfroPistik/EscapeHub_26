package com.team.puzzle;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.team.puzzle.CollaborativeContributionStore.Contribution;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CollaborativeRuleTest {

    private static final List<String> PARTS = List.of("PART_A", "PART_B");

    @Test
    void allPartsFromTwoUsers_isSatisfied() {
        assertTrue(CollaborativeRule.isSatisfied(PARTS,
                Map.of("PART_A", new Contribution(1, "1816"), "PART_B", new Contribution(2, "MS"))));
    }

    @Test
    void allPartsFromOneUser_isNotSatisfied() {
        assertFalse(CollaborativeRule.isSatisfied(PARTS,
                Map.of("PART_A", new Contribution(1, "1816"), "PART_B", new Contribution(1, "MS"))));
    }

    @Test
    void missingPart_isNotSatisfied() {
        assertFalse(CollaborativeRule.isSatisfied(PARTS, Map.of("PART_A", new Contribution(1, "1816"))));
    }
}

