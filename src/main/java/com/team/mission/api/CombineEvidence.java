
package com.team.mission.api;

import java.util.Set;

public record CombineEvidence(Set<String> evidenceIds) implements Action {
    public CombineEvidence {
        evidenceIds = evidenceIds == null ? Set.of() : Set.copyOf(evidenceIds);
    }

    public CombineEvidence(String firstEvidenceId, String secondEvidenceId) {
        this(Set.of(firstEvidenceId, secondEvidenceId));
    }
}
