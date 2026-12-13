package com.team.mission.engine;

import com.team.mission.api.Applied;
import com.team.mission.api.MissionState;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.fixture.VillaDiodatiFixture;
import com.team.mission.model.MissionDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.team.mission.fixture.VillaDiodatiFixture.*;
import static org.assertj.core.api.Assertions.assertThat;

/** E3-S3: ο παίκτης μπορεί να ξεκινήσει από οποιαδήποτε διαδρομή. */
class VillaDiodatiRoutesTest {

    private final StandardMissionEngine engine = new StandardMissionEngine();
    private final MissionDefinition definition = VillaDiodatiFixture.definition();

    @Test
    void initialStateUnlocksAllThreeRoutesButNotTheFinalStage() {
        MissionState state = engine.initialState(definition);

        assertThat(state.unlockedStageIds())
                .containsExactlyInAnyOrder(STAGE_LETTER, STAGE_PORTRAIT, STAGE_BOOK);
    }

    @ParameterizedTest
    @ValueSource(strings = {P_LETTER, P_PORTRAIT, P_BOOK})
    void everyRoutePuzzleCanBeStartedFromTheInitialState(String puzzleId) {
        MissionState state = engine.initialState(definition);

        assertThat(engine.canPerform(definition, state, new SubmitAnswer(puzzleId, "x"))).isTrue();
        assertThat(engine.apply(definition, state, new SubmitAnswer(puzzleId, solutionOf(puzzleId))))
                .isInstanceOf(Applied.class);
    }

    @Test
    void solvingOneRouteDoesNotLockTheOthers() {
        MissionState state = solve(engine, definition, engine.initialState(definition), P_BOOK);

        assertThat(state.unlockedStageIds())
                .containsExactlyInAnyOrder(STAGE_LETTER, STAGE_PORTRAIT, STAGE_BOOK);
        assertThat(engine.canPerform(definition, state, new SubmitAnswer(P_LETTER, "x"))).isTrue();
        assertThat(engine.canPerform(definition, state, new SubmitAnswer(P_PORTRAIT, "x"))).isTrue();
    }
}