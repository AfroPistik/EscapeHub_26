
package com.team.mission.api;

import java.util.LinkedHashSet;
import java.util.Set;

public record CombineEvidence(Set<String> evidenceIds) implements Action {

    public CombineEvidence {
        if (evidenceIds == null) {
            evidenceIds = Set.of();
        } else {
            Set<String> sanitized = new LinkedHashSet<>();
            for (String id : evidenceIds) {
                if (id != null && !id.isBlank()) {
                    sanitized.add(id);
                }
            }
            evidenceIds = Set.copyOf(sanitized);
        }
    }

    public CombineEvidence(String first, String second) {
        this(toSafeSet(first, second));
    }

    private static Set<String> toSafeSet(String first, String second) {
        Set<String> items = new LinkedHashSet<>();
        if (first != null && !first.isBlank()) {
            items.add(first);
        }
        if (second != null && !second.isBlank()) {
            items.add(second);
        }
        return Set.copyOf(items);
    }
}

