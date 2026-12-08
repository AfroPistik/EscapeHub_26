
package com.team.mission.api;

import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.RevealWhen;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class RevealedEvidenceFilter {

    public List<Evidence> getRevealedEvidences(MissionDefinition definition, MissionState state) {
        return filterRevealed(definition, state);
    }

    public static List<Evidence> filterRevealed(MissionDefinition definition, MissionState state) {
        Objects.requireNonNull(definition, "Mission definition must not be null");
        Objects.requireNonNull(state, "Mission state must not be null");

        return definition.evidences().stream()
                .filter(evidence -> state.revealedEvidenceIds().contains(evidence.id()))
                .filter(evidence -> areRevealConditionsMet(definition, state, evidence.id()))
                .toList();
    }

    private static boolean areRevealConditionsMet(
            MissionDefinition definition,
            MissionState state,
            String evidenceId
    ) {
        return definition.rules().stream()
                .filter(RevealWhen.class::isInstance)
                .map(RevealWhen.class::cast)
                .filter(rule -> rule.targetEvidenceId().equals(evidenceId))
                .allMatch(rule -> state.solvedPuzzleIds().contains(rule.conditionPuzzleId()));
    }
}

