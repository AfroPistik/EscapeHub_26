package com.team.mission.model;

import java.util.Set;

public record MissionDefinition(
        String id,
        String title,
        String description,
        Set<Evidence> evidences,
        Set<Stage> stages,
        Set<Puzzle> puzzles,
        Set<Rule> rules,
        Set<String> initialUnlockedStageIds,
        Set<String> initialRevealedEvidenceIds
) {}