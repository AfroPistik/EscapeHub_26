package com.team.mission.engine;

import com.team.mission.api.Action;
import com.team.mission.api.MissionEngine;
import com.team.mission.api.MissionState;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RequiresAll;
import com.team.mission.model.Stage;
import com.team.mission.model.Status;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class StandardMissionEngineTest {

    private final MissionEngine engine = new StandardMissionEngine();

    @Test
    void testInitialStateCreation() {
        var evidence = new Evidence("ev-note-1", "Σημείωση", true, "LOCAL_TEXT", null, "Περιεχόμενο");
        var stage = new Stage("stage-lab", "Εργαστήριο", Set.of(), Set.of());
        var puzzle = new Puzzle("p1", "Γρίφος", "1610", "TEXT_ANSWER", Set.of());
        var rule = new RequiresAll("rule-1", "stage-final", Set.of("ev-note-1"));

        var definition = new MissionDefinition(
                "alchemist-tower-1650",
                "Ο Πύργος του Αλχημιστή",
                "Περιγραφή",
                Set.of(evidence),
                Set.of(stage),
                Set.of(puzzle),
                Set.of(rule),
                Set.of("stage-lab"),
                Set.of("ev-note-1")
        );

        MissionState state = engine.initialState(definition);

        assertThat(state).isNotNull();
        assertThat(state.status()).isEqualTo(Status.ACTIVE);
        assertThat(state.revealedEvidenceIds()).containsExactly("ev-note-1");
        assertThat(state.unlockedStageIds()).containsExactly("stage-lab");
        assertThat(state.solvedPuzzleIds()).isEmpty();
    }

    @Test
    void canPerformIsFalseWhenMissionIsCompleted() {
        MissionState completed = new MissionState(Set.of(), Set.of("stage-lab"), Set.of("p1"), Status.COMPLETED);

        assertThat(engine.canPerform(completed, new Action() { })).isFalse();
    }

    @Test
    void canPerformIsTrueWhenMissionIsActive() {
        MissionState active = new MissionState(Set.of(), Set.of("stage-lab"), Set.of(), Status.ACTIVE);

        assertThat(engine.canPerform(active, new Action() { })).isTrue();
    }
}