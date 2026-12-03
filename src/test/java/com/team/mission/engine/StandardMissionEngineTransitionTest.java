
package com.team.mission.engine;

import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.InspectItem;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RequiresAll;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Stage;
import com.team.mission.model.Status;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class StandardMissionEngineTransitionTest {

    private StandardMissionEngine engine;
    private MissionDefinition definition;

    @BeforeEach
    void setUp() {
        var ev1 = new Evidence("ev-1", "Σημείωση", true, "LOCAL_TEXT", null, "Κείμενο 1");
        var ev2 = new Evidence("ev-2", "Κλειδί", false, "LOCAL_TEXT", null, "Κείμενο 2");
        var ev3 = new Evidence("ev-3", "Χάρτης", false, "LOCAL_TEXT", null, "Κείμενο 3");

        var stage1 = new Stage("stage-1", "Είσοδος", Set.of("stage-2"), Set.of("p-1"));
        var stage2 = new Stage("stage-2", "Κρύπτη", Set.of(), Set.of("p-2"));

        var puzzle1 = new Puzzle("p-1", "Πρώτος γρίφος", "1610", "TEXT_ANSWER", Set.of());
        var puzzle2 = new Puzzle("p-2", "Δεύτερος γρίφος", "ALPHA", "TEXT_ANSWER", Set.of("p-1"));

        var revealRule = new RevealWhen("r-reveal", "ev-2", "p-1");
        var unlockRule = new RequiresAll("r-unlock", "stage-2", Set.of("ev-1", "ev-2"));

        definition = new MissionDefinition(
                "mission-1",
                "Αποστολή",
                "Περιγραφή",
                Set.of(ev1, ev2, ev3),
                Set.of(stage1, stage2),
                Set.of(puzzle1, puzzle2),
                Set.of(revealRule, unlockRule),
                Set.of("stage-1"),
                Set.of("ev-1")
        );
        engine = new StandardMissionEngine(definition);
    }

    @Test
    void submitAnswerSolvesPuzzleAndRevealsEvidence() {
        MissionState initial = engine.initialState(definition);

        ApplyResult result = engine.apply(initial, new SubmitAnswer("p-1", "1610"));

        assertThat(result).isInstanceOf(Applied.class);
        MissionState updated = ((Applied) result).newState();
        assertThat(updated.solvedPuzzleIds()).containsExactly("p-1");
        assertThat(updated.revealedEvidenceIds()).containsExactlyInAnyOrder("ev-1", "ev-2");
        assertThat(updated.unlockedStageIds()).containsExactly("stage-1");
        assertThat(updated.status()).isEqualTo(Status.ACTIVE);
    }

    @Test
    void combineEvidenceUnlocksTargetStageInNormalFlow() {
        MissionState initial = engine.initialState(definition);
        MissionState afterPuzzle = ((Applied) engine.apply(initial, new SubmitAnswer("p-1", "1610"))).newState();

        ApplyResult result = engine.apply(afterPuzzle, new CombineEvidence("ev-1", "ev-2"));

        assertThat(result).isInstanceOf(Applied.class);
        MissionState updated = ((Applied) result).newState();
        assertThat(updated.unlockedStageIds()).containsExactlyInAnyOrder("stage-1", "stage-2");
    }

    @Test
    void submitAnswerTransitionsToCompletedWhenAllPuzzlesSolved() {
        MissionState initial = engine.initialState(definition);
        MissionState afterP1 = ((Applied) engine.apply(initial, new SubmitAnswer("p-1", "1610"))).newState();
        MissionState afterCombine = ((Applied) engine.apply(afterP1, new CombineEvidence("ev-1", "ev-2"))).newState();

        ApplyResult result = engine.apply(afterCombine, new SubmitAnswer("p-2", "ALPHA"));

        assertThat(result).isInstanceOf(Applied.class);
        MissionState completed = ((Applied) result).newState();
        assertThat(completed.solvedPuzzleIds()).containsExactlyInAnyOrder("p-1", "p-2");
        assertThat(completed.status()).isEqualTo(Status.COMPLETED);
    }

    @Test
    void inspectItemRevealsUnlockedEvidence() {
        MissionState initial = engine.initialState(definition);

        ApplyResult result = engine.apply(initial, new InspectItem("ev-3"));

        assertThat(result).isInstanceOf(Applied.class);
        MissionState updated = ((Applied) result).newState();
        assertThat(updated.revealedEvidenceIds()).containsExactlyInAnyOrder("ev-1", "ev-3");
    }

    @Test
    void inspectItemRejectsLockedEvidence() {
        MissionState initial = engine.initialState(definition);

        ApplyResult result = engine.apply(initial, new InspectItem("ev-2"));

        assertThat(result).isInstanceOf(Rejected.class);
    }

    @Test
    void submitAnswerRejectsAlreadySolvedPuzzle() {
        MissionState initial = engine.initialState(definition);
        MissionState afterP1 = ((Applied) engine.apply(initial, new SubmitAnswer("p-1", "1610"))).newState();

        ApplyResult result = engine.apply(afterP1, new SubmitAnswer("p-1", "1610"));

        assertThat(result).isInstanceOf(Rejected.class);
    }

    @Test
    void submitAnswerRejectsWhenPrerequisitePuzzleNotSolved() {
        MissionState initial = engine.initialState(definition);

        ApplyResult result = engine.apply(initial, new SubmitAnswer("p-2", "ALPHA"));

        assertThat(result).isInstanceOf(Rejected.class);
    }

    @Test
    void submitAnswerRejectsWhenStageIsLocked() {
        MissionState initial = engine.initialState(definition);
        MissionState afterP1 = ((Applied) engine.apply(initial, new SubmitAnswer("p-1", "1610"))).newState();

        ApplyResult result = engine.apply(afterP1, new SubmitAnswer("p-2", "ALPHA"));

        assertThat(result).isInstanceOf(Rejected.class);
    }

    @Test
    void combineEvidenceRejectsFewerThanTwoItems() {
        MissionState initial = engine.initialState(definition);

        ApplyResult result = engine.apply(initial, new CombineEvidence(Set.of("ev-1")));

        assertThat(result).isInstanceOf(Rejected.class);
    }

    @Test
    void applyRejectsActionWhenMissionIsCompleted() {
        MissionState initial = engine.initialState(definition);
        MissionState afterP1 = ((Applied) engine.apply(initial, new SubmitAnswer("p-1", "1610"))).newState();
        MissionState afterCombine = ((Applied) engine.apply(afterP1, new CombineEvidence("ev-1", "ev-2"))).newState();
        MissionState completed = ((Applied) engine.apply(afterCombine, new SubmitAnswer("p-2", "ALPHA"))).newState();

        ApplyResult result = engine.apply(completed, new InspectItem("ev-3"));

        assertThat(result).isInstanceOf(Rejected.class);
    }

    @Test
    void rejectedActionDoesNotMutateOriginalState() {
        MissionState initial = engine.initialState(definition);

        ApplyResult wrongAnswer = engine.apply(initial, new SubmitAnswer("p-1", "WRONG"));
        ApplyResult unrevealedCombine = engine.apply(initial, new CombineEvidence("ev-1", "ev-2"));

        assertThat(wrongAnswer).isInstanceOf(Rejected.class);
        assertThat(unrevealedCombine).isInstanceOf(Rejected.class);
        assertThat(initial.revealedEvidenceIds()).containsExactly("ev-1");
        assertThat(initial.unlockedStageIds()).containsExactly("stage-1");
        assertThat(initial.solvedPuzzleIds()).isEmpty();
        assertThat(initial.status()).isEqualTo(Status.ACTIVE);
    }
}

