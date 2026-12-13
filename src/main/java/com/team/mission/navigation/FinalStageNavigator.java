package com.team.mission.navigation;

import com.team.mission.api.MissionState;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.RequiresAll;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * Κατάσταση των τελικών σταδίων: στάδια που ξεκλειδώνουν με RequiresAll και δεν είναι
 * ξεκλείδωτα από την αρχή. Το μήνυμα λέει πόσα ευρήματα λείπουν, ποτέ ποια ή τι περιέχουν.
 */
@Component
public class FinalStageNavigator {

    public record FinalStageStatus(String stageId, String title, boolean unlocked,
                                   int requiredCount, int missingCount, String message) { }

    public List<FinalStageStatus> finalStages(MissionDefinition definition, MissionState state) {
        return definition.rules().stream()
                .filter(RequiresAll.class::isInstance)
                .map(RequiresAll.class::cast)
                .filter(rule -> !definition.initialUnlockedStageIds().contains(rule.targetStageId()))
                .map(rule -> statusOf(definition, state, rule))
                .sorted(Comparator.comparing(FinalStageStatus::stageId))
                .toList();
    }

    private FinalStageStatus statusOf(MissionDefinition definition, MissionState state, RequiresAll rule) {
        String stageId = rule.targetStageId();
        String title = definition.stages().stream()
                .filter(stage -> stage.id().equals(stageId))
                .map(stage -> stage.title())
                .findFirst()
                .orElse(stageId);
        boolean unlocked = state.unlockedStageIds().contains(stageId);
        int required = rule.requiredEvidenceIds().size();
        int missing = rule.missingEvidence(state.revealedEvidenceIds()).size();
        String message = unlocked
                ? "Το τελικό στάδιο ξεκλείδωσε."
                : "Το τελικό στάδιο παραμένει κλειδωμένο. Λείπουν " + missing + " από " + required + " ευρήματα.";
        return new FinalStageStatus(stageId, title, unlocked, required, missing, message);
    }
}