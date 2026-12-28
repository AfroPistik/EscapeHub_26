package com.team.puzzle;

import com.team.puzzle.CollaborativeContributionStore.Contribution;
import java.util.List;
import java.util.Map;

/** Ο κανόνας του E6-S4: λύνεται μόνο αν δοθούν όλα τα κομμάτια από ≥2 διαφορετικούς χρήστες. */
public final class CollaborativeRule {

    public static final int MIN_CONTRIBUTORS = 2;

    private CollaborativeRule() {
    }

    public static boolean isSatisfied(List<String> partIds, Map<String, Contribution> contributions) {
        boolean allPartsGiven = partIds.stream().allMatch(contributions::containsKey);
        long distinctUsers = contributions.values().stream().map(Contribution::userId).distinct().count();
        return allPartsGiven && distinctUsers >= MIN_CONTRIBUTORS;
    }
}

