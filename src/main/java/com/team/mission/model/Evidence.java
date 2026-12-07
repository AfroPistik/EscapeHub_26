package com.team.mission.model;

public record Evidence(
        String id,
        String title,
        boolean initiallyRevealed,
        String sourceType,
        String externalQueryKey,
        String content
) {}