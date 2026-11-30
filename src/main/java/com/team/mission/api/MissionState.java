package com.team.mission.api;

import com.team.mission.model.Status;

import java.util.Set;

public record MissionState(
        Set<String> revealedEvidenceIds,
        Set<String> unlockedStageIds,
        Set<String> solvedPuzzleIds,
        Status status
) {}