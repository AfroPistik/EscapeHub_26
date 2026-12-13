package com.team.mission.navigation;

import com.team.mission.api.MissionState;
import com.team.mission.engine.StandardMissionEngine;
import com.team.mission.fixture.VillaDiodatiFixture;
import com.team.mission.model.MissionDefinition;
import com.team.mission.navigation.FinalStageNavigator.FinalStageStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.team.mission.fixture.VillaDiodatiFixture.*;
import static org.assertj.core.api.Assertions.assertThat;

class FinalStageNavigatorTest {

    private final StandardMissionEngine engine = new StandardMissionEngine();
    private final MissionDefinition definition = VillaDiodatiFixture.definition();
    private final FinalStageNavigator navigator = new FinalStageNavigator();

    @Test
    void reportsTheSingleFinalStageAsLockedWithAllEvidenceMissing() {
        List<FinalStageStatus> result = navigator.finalStages(definition, engine.initialState(definition));

        assertThat(result).hasSize(1);
        FinalStageStatus status = result.get(0);
        assertThat(status.stageId()).isEqualTo(STAGE_FINAL);
        assertThat(status.unlocked()).isFalse();
        assertThat(status.requiredCount()).isEqualTo(3);
        assertThat(status.missingCount()).isEqualTo(3);
    }

    @Test
    void missingCountDropsAsRoutesAreSolved() {
        MissionState state = solve(engine, definition, engine.initialState(definition), P_LETTER);
        state = solve(engine, definition, state, P_BOOK);

        FinalStageStatus status = navigator.finalStages(definition, state).get(0);

        assertThat(status.unlocked()).isFalse();
        assertThat(status.missingCount()).isEqualTo(1);
    }

    @Test
    void messageDoesNotLeakEvidenceIdsOrSolutions() {
        MissionState state = solve(engine, definition, engine.initialState(definition), P_LETTER);

        String message = navigator.finalStages(definition, state).get(0).message();

        assertThat(message).doesNotContain(EV_LETTER, EV_PORTRAIT, EV_BOOK)
                .doesNotContain(solutionOf(P_LETTER), solutionOf(P_PORTRAIT), solutionOf(P_BOOK));
    }

    @Test
    void reportsUnlockedWhenAllThreeEvidenceAreRevealed() {
        MissionState state = engine.initialState(definition);
        for (String puzzleId : ROUTE_PUZZLES) {
            state = solve(engine, definition, state, puzzleId);
        }

        FinalStageStatus status = navigator.finalStages(definition, state).get(0);

        assertThat(status.unlocked()).isTrue();
        assertThat(status.missingCount()).isZero();
    }
}