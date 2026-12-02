package com.team.mission.model;

public record RevealWhen(
        String id,
        String targetEvidenceId,
        String conditionPuzzleId
) implements Rule {}