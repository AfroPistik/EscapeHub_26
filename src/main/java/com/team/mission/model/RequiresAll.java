package com.team.mission.model;

import java.util.Set;
import java.util.stream.Collectors;

public record RequiresAll(
        String id,
        String targetStageId,
        Set<String> requiredEvidenceIds
) implements Rule {
    public RequiresAll {
        requiredEvidenceIds = requiredEvidenceIds == null ? Set.of() : Set.copyOf(requiredEvidenceIds);
    }

    public Set<String> missingEvidence(Set<String> currentRevealedEvidenceIds) {
        return requiredEvidenceIds.stream()
                .filter(ev -> !currentRevealedEvidenceIds.contains(ev))
                .collect(Collectors.toUnmodifiableSet());
    }
}