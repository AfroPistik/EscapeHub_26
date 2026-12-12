package com.team.mission.navigation;

import com.team.mission.api.MissionState;
import com.team.mission.engine.StandardMissionEngine;
import com.team.mission.fixture.VillaDiodatiFixture;
import com.team.mission.model.MissionDefinition;
import com.team.mission.navigation.RouteNavigator.RouteView;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.team.mission.fixture.VillaDiodatiFixture.*;
import static org.assertj.core.api.Assertions.assertThat;

class RouteNavigatorTest {

    private final StandardMissionEngine engine = new StandardMissionEngine();
    private final MissionDefinition definition = VillaDiodatiFixture.definition();
    private final RouteNavigator navigator = new RouteNavigator();

    @Test
    void initialStateOffersExactlyThreeUnlockedRoutes() {
        List<RouteView> routes = navigator.routes(definition, engine.initialState(definition));

        assertThat(routes).extracting(RouteView::stageId)
                .containsExactlyInAnyOrder(STAGE_LETTER, STAGE_PORTRAIT, STAGE_BOOK);
        assertThat(routes).allMatch(RouteView::unlocked);
        assertThat(routes).noneMatch(RouteView::completed);
    }

    @Test
    void finalStageIsNotListedAsARoute() {
        List<RouteView> routes = navigator.routes(definition, engine.initialState(definition));

        assertThat(routes).extracting(RouteView::stageId).doesNotContain(STAGE_FINAL);
    }

    @Test
    void onlyTheSolvedRouteIsMarkedCompleted() {
        MissionState state = solve(engine, definition, engine.initialState(definition), P_PORTRAIT);

        List<RouteView> routes = navigator.routes(definition, state);

        assertThat(routes).filteredOn(RouteView::completed)
                .extracting(RouteView::stageId).containsExactly(STAGE_PORTRAIT);
        assertThat(routes).allMatch(RouteView::unlocked);
    }
}