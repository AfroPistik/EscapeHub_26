package com.team.mission.model;

import java.util.Set;

public record Stage(
        String id,
        String title,
        Set<String> connectedStageIds,
        Set<String> requiredPuzzleIds
) {}