package com.team.mission.model;

import java.util.Set;

public record Puzzle(
        String id,
        String description,
        String solution,
        String puzzleType,
        Set<String> prerequisitePuzzleIds
) {}