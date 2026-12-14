package com.team.mission.engine;

import com.team.mission.api.MissionState;
import com.team.mission.fixture.VillaDiodatiFixture;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.RequiresAll;
import com.team.mission.navigation.FinalStageNavigator;
import com.team.mission.navigation.FinalStageNavigator.FinalStageStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.team.mission.fixture.VillaDiodatiFixture.*;
import static org.assertj.core.api.Assertions.assertThat;

/** E3-S4 T2: και τα 8 υποσύνολα των 3 διαδρομών (7 ελλιπή + το πλήρες). */
class FinalStageSubsetsTest {

    private final StandardMissionEngine engine = new StandardMissionEngine();
    private final MissionDefinition definition = VillaDiodatiFixture.definition();
    private final FinalStageNavigator navigator = new FinalStageNavigator();

    static Stream<List<String>> allSubsets() {
        return IntStream.range(0, 8).mapToObj(mask -> {
            List<String> subset = new ArrayList<>();
            for (int i = 0; i < ROUTE_PUZZLES.size(); i++) {
                if ((mask & (1 << i)) != 0) {
                    subset.add(ROUTE_PUZZLES.get(i));
                }
            }
            return subset;
        });
    }

    @ParameterizedTest
    @MethodSource("allSubsets")
    void finalStageUnlocksOnlyWhenAllThreeRoutesAreSolved(List<String> solvedRoutes) {
        MissionState state = engine.initialState(definition);
        for (String puzzleId : solvedRoutes) {
            state = solve(engine, definition, state, puzzleId);
        }

        boolean full = solvedRoutes.size() == ROUTE_PUZZLES.size();
        FinalStageStatus status = navigator.finalStages(definition, state).get(0);

        assertThat(state.unlockedStageIds().contains(STAGE_FINAL)).isEqualTo(full);
        assertThat(status.unlocked()).isEqualTo(full);
        assertThat(status.missingCount()).isEqualTo(ROUTE_PUZZLES.size() - solvedRoutes.size());
    }

    @Test
    void requiresAllReportsMissingEvidenceForEverySubset() {
        RequiresAll rule = new RequiresAll("r", STAGE_FINAL, Set.of(EV_LETTER, EV_PORTRAIT, EV_BOOK));

        assertThat(rule.missingEvidence(Set.of())).hasSize(3);
        assertThat(rule.missingEvidence(Set.of(EV_LETTER))).containsExactlyInAnyOrder(EV_PORTRAIT, EV_BOOK);
        assertThat(rule.missingEvidence(Set.of(EV_LETTER, EV_BOOK))).containsExactly(EV_PORTRAIT);
        assertThat(rule.missingEvidence(Set.of(EV_LETTER, EV_PORTRAIT, EV_BOOK))).isEmpty();
    }
}