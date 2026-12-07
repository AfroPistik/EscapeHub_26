package com.team.mission.engine;

import com.team.mission.api.Action;
import com.team.mission.api.MissionEngine;
import com.team.mission.api.MissionState;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RequiresAll;
import com.team.mission.model.Stage;
import com.team.mission.model.Status;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StandardMissionEngineTest {

    private final MissionEngine engine = new StandardMissionEngine();

    private MissionDefinition sampleDefinition() {
        var evidence = new Evidence("ev-note-1", "Σημείωση", true, "LOCAL_TEXT", null, "Περιεχόμενο");
        var stage = new Stage("stage-lab", "Εργαστήριο", Set.of(), Set.of());
        var puzzle = new Puzzle("p1", "Γρίφος", "1610", "TEXT_ANSWER", Set.of());
        var rule = new RequiresAll("rule-1", "stage-final", Set.of("ev-note-1"));
        return new MissionDefinition(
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
    }

    @Test
    void testInitialStateCreation() {
        MissionState state = engine.initialState(sampleDefinition());

        assertThat(state).isNotNull();
        assertThat(state.revealedEvidenceIds()).containsExactly("ev-note-1");
        assertThat(state.unlockedStageIds()).containsExactly("stage-lab");
        assertThat(state.solvedPuzzleIds()).isEmpty();
        assertThat(state.status()).isEqualTo(Status.ACTIVE);
    }

    @Test
    void initialStateRequiresDefinition() {
        assertThatThrownBy(() -> engine.initialState(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void canPerformIsFalseWhenMissionIsCompleted() {
        MissionDefinition definition = sampleDefinition();
        MissionState completed = new MissionState(Set.of(), Set.of("stage-lab"), Set.of("p1"), Status.COMPLETED);

        assertThat(engine.canPerform(definition, completed, new SubmitAnswer("p1", "1610"))).isFalse();
    }

    @Test
    void canPerformIsTrueForValidActionOnActiveMission() {
        MissionDefinition definition = sampleDefinition();
        MissionState active = new MissionState(Set.of(), Set.of("stage-lab"), Set.of(), Status.ACTIVE);

        assertThat(engine.canPerform(definition, active, new SubmitAnswer("p1", "1610"))).isTrue();
        assertThat(engine.canPerform(definition, active, new Action() { })).isFalse();
    }
}