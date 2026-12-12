package com.team.mission.navigation;

import com.team.mission.api.MissionState;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Stage;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * Διαδρομές διερεύνησης = τα στάδια που είναι ξεκλείδωτα από την αρχή.
 * Καθαρή λογική πάνω στον ορισμό και την κατάσταση, χωρίς βάση.
 */
@Component
public class RouteNavigator {

    public record RouteView(String stageId, String title, boolean unlocked, boolean completed,
                            int solvedPuzzles, int totalPuzzles) { }

    public List<RouteView> routes(MissionDefinition definition, MissionState state) {
        return definition.stages().stream()
                .filter(stage -> definition.initialUnlockedStageIds().contains(stage.id()))
                .map(stage -> view(stage, state))
                .sorted(Comparator.comparing(RouteView::stageId))
                .toList();
    }

    private RouteView view(Stage stage, MissionState state) {
        int total = stage.requiredPuzzleIds().size();
        int solved = (int) stage.requiredPuzzleIds().stream()
                .filter(state.solvedPuzzleIds()::contains)
                .count();
        return new RouteView(
                stage.id(),
                stage.title(),
                state.unlockedStageIds().contains(stage.id()),
                total > 0 && solved == total,
                solved,
                total);
    }
}