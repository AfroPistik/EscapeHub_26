package com.team.mission.engine;

import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.InspectItem;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;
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

/**
 * Αποστολή δοκιμής:
 * ev-1 αποκαλυμμένο στην αρχή, ev-2 αποκαλύπτεται όταν λυθεί ο p-1, ev-3 είναι ελεύθερο.
 * stage-2 ξεκλειδώνει όταν αποκαλυφθούν ev-1 και ev-2, stage-3 όταν αποκαλυφθούν ev-1 και ev-3.
 * Ο p-2 ανήκει στο stage-2 και απαιτεί τον p-1.
 * Τελικά στάδια (E9) είναι τα stage-2 και stage-3: η αποστολή ολοκληρώνεται όταν ξεκλειδώσουν και τα δύο.
 */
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
        var stage3 = new Stage("stage-3", "Έξοδος", Set.of(), Set.of());

        var puzzle1 = new Puzzle("p-1", "Πρώτος γρίφος", "1610", "TEXT_ANSWER", Set.of());
        var puzzle2 = new Puzzle("p-2", "Δεύτερος γρίφος", "ALPHA", "TEXT_ANSWER", Set.of("p-1"));

        var revealRule = new RevealWhen("r-reveal", "ev-2", "p-1");
        var unlockRule = new RequiresAll("r-unlock", "stage-2", Set.of("ev-1", "ev-2"));
        var finalRule = new RequiresAll("r-final", "stage-3", Set.of("ev-1", "ev-3"));

        definition = new MissionDefinition(
                "mission-1",
                "Αποστολή",
                "Περιγραφή",
                Set.of(ev1, ev2, ev3),
                Set.of(stage1, stage2, stage3),
                Set.of(puzzle1, puzzle2),
                Set.of(revealRule, unlockRule, finalRule),
                Set.of("stage-1"),
                Set.of("ev-1")
        );
        engine = new StandardMissionEngine();
    }

    // ---------- Βοηθητικά ----------

    private MissionState initial() {
        return engine.initialState(definition);
    }

    private MissionState applied(MissionState state, Action action) {
        ApplyResult result = engine.apply(definition, state, action);
        assertThat(result).isInstanceOf(Applied.class);
        return ((Applied) result).newState();
    }

    private void assertRejected(ApplyResult result, RejectionReason expected) {
        assertThat(result).isInstanceOf(Rejected.class);
        assertThat(((Rejected) result).code()).isEqualTo(expected);
    }

    private MissionDefinition lockedStageDefinition() {
        var open = new Stage("stage-open", "Ανοιχτό", Set.of(), Set.of("p-open"));
        var hidden = new Stage("stage-hidden", "Κρυφό", Set.of(), Set.of("p-hidden"));
        var pOpen = new Puzzle("p-open", "Ανοιχτός γρίφος", "A", "TEXT_ANSWER", Set.of());
        var pHidden = new Puzzle("p-hidden", "Κρυφός γρίφος", "B", "TEXT_ANSWER", Set.of());
        return new MissionDefinition(
                "mission-locked", "Κλειδωμένη", "Περιγραφή",
                Set.of(), Set.of(open, hidden), Set.of(pOpen, pHidden), Set.of(),
                Set.of("stage-open"), Set.of());
    }

    // ---------- SubmitAnswer ----------

    @Test
    void solvingPuzzleRevealsEvidenceAndUnlocksStageByRule() {
        MissionState updated = applied(initial(), new SubmitAnswer("p-1", "1610"));

        assertThat(updated.solvedPuzzleIds()).containsExactly("p-1");
        assertThat(updated.revealedEvidenceIds()).containsExactlyInAnyOrder("ev-1", "ev-2");
        assertThat(updated.unlockedStageIds()).containsExactlyInAnyOrder("stage-1", "stage-2");
        assertThat(updated.status()).isEqualTo(Status.ACTIVE);
    }

    @Test
    void answerIsCaseAndWhitespaceInsensitive() {
        MissionState afterP1 = applied(initial(), new SubmitAnswer("p-1", "1610"));

        MissionState afterP2 = applied(afterP1, new SubmitAnswer("p-2", "  alpha "));

        assertThat(afterP2.solvedPuzzleIds()).containsExactlyInAnyOrder("p-1", "p-2");
    }

    @Test
    void submitAnswerRejectsWrongAnswerAndNullAnswer() {
        assertRejected(engine.apply(definition, initial(), new SubmitAnswer("p-1", "WRONG")),
                RejectionReason.INCORRECT_ANSWER);
        assertRejected(engine.apply(definition, initial(), new SubmitAnswer("p-1", null)),
                RejectionReason.INCORRECT_ANSWER);
    }

    @Test
    void submitAnswerRejectsUnknownPuzzle() {
        assertRejected(engine.apply(definition, initial(), new SubmitAnswer("p-99", "x")),
                RejectionReason.PUZZLE_NOT_FOUND);
    }

    @Test
    void submitAnswerRejectsAlreadySolvedPuzzle() {
        MissionState afterP1 = applied(initial(), new SubmitAnswer("p-1", "1610"));

        assertRejected(engine.apply(definition, afterP1, new SubmitAnswer("p-1", "1610")),
                RejectionReason.PUZZLE_ALREADY_SOLVED);
    }

    @Test
    void submitAnswerRejectsWhenPrerequisitePuzzleNotSolved() {
        assertRejected(engine.apply(definition, initial(), new SubmitAnswer("p-2", "ALPHA")),
                RejectionReason.PREREQUISITE_NOT_SOLVED);
    }

    @Test
    void submitAnswerRejectsPuzzleInLockedStage() {
        MissionDefinition locked = lockedStageDefinition();
        MissionState state = engine.initialState(locked);

        assertRejected(engine.apply(locked, state, new SubmitAnswer("p-hidden", "B")),
                RejectionReason.STAGE_LOCKED);
        assertThat(engine.apply(locked, state, new SubmitAnswer("p-open", "A"))).isInstanceOf(Applied.class);
    }

    // ---------- InspectItem ----------

    @Test
    void inspectItemRevealsFreeEvidenceAndUnlocksStageByRule() {
        MissionState updated = applied(initial(), new InspectItem("ev-3"));

        assertThat(updated.revealedEvidenceIds()).containsExactlyInAnyOrder("ev-1", "ev-3");
        assertThat(updated.unlockedStageIds()).containsExactlyInAnyOrder("stage-1", "stage-3");
        assertThat(updated.solvedPuzzleIds()).isEmpty();
    }

    @Test
    void inspectItemRejectsEvidenceLockedByUnsolvedPuzzle() {
        assertRejected(engine.apply(definition, initial(), new InspectItem("ev-2")),
                RejectionReason.EVIDENCE_LOCKED);
    }

    @Test
    void inspectItemRejectsUnknownAndAlreadyRevealedEvidence() {
        assertRejected(engine.apply(definition, initial(), new InspectItem("ev-99")),
                RejectionReason.EVIDENCE_NOT_FOUND);
        assertRejected(engine.apply(definition, initial(), new InspectItem("ev-1")),
                RejectionReason.ALREADY_REVEALED);
    }

    // ---------- CombineEvidence ----------

    @Test
    void combineEvidenceRejectsFewerThanTwoItemsDuplicatesAndNullIds() {
        MissionState state = initial();

        assertRejected(engine.apply(definition, state, new CombineEvidence(Set.of("ev-1"))),
                RejectionReason.INSUFFICIENT_EVIDENCE);
        assertRejected(engine.apply(definition, state, new CombineEvidence("ev-1", "ev-1")),
                RejectionReason.INSUFFICIENT_EVIDENCE);
        assertRejected(engine.apply(definition, state, new CombineEvidence(null, "ev-1")),
                RejectionReason.INSUFFICIENT_EVIDENCE);
    }

    @Test
    void combineEvidenceRejectsUnrevealedEvidence() {
        assertRejected(engine.apply(definition, initial(), new CombineEvidence("ev-1", "ev-2")),
                RejectionReason.EVIDENCE_NOT_REVEALED);
    }

    @Test
    void combineEvidenceRejectsCombinationWithoutRule() {
        // Αποθηκευμένη κατάσταση, ώστε η αποστολή να μην έχει ήδη ολοκληρωθεί (το stage-2 μένει κλειδωμένο).
        MissionState state = new MissionState(
                Set.of("ev-1", "ev-2", "ev-3"), Set.of("stage-1"), Set.of("p-1"), Status.ACTIVE);

        assertRejected(engine.apply(definition, state, new CombineEvidence("ev-2", "ev-3")),
                RejectionReason.INVALID_COMBINATION);
    }

    @Test
    void combineEvidenceRejectsWhenStageWasAlreadyUnlockedAutomatically() {
        MissionState afterP1 = applied(initial(), new SubmitAnswer("p-1", "1610"));

        assertRejected(engine.apply(definition, afterP1, new CombineEvidence("ev-1", "ev-2")),
                RejectionReason.STAGE_ALREADY_UNLOCKED);
    }

    @Test
    void combineEvidenceUnlocksStageWhenItIsStillLocked() {
        // Κατάσταση που προέρχεται από αποθηκευμένα δεδομένα: τα στοιχεία είναι αποκαλυμμένα, το στάδιο όχι.
        MissionState stored = new MissionState(Set.of("ev-1", "ev-2"), Set.of("stage-1"), Set.of(), Status.ACTIVE);

        MissionState updated = applied(stored, new CombineEvidence("ev-1", "ev-2"));

        assertThat(updated.unlockedStageIds()).containsExactlyInAnyOrder("stage-1", "stage-2");
        assertThat(updated.revealedEvidenceIds()).containsExactlyInAnyOrder("ev-1", "ev-2");
    }

    // ---------- Ολοκλήρωση αποστολής (E9) ----------

    @Test
    void missionCompletesWhenFinalStagesAreUnlockedAndTheirPuzzlesSolved() {
        MissionState afterP1 = applied(initial(), new SubmitAnswer("p-1", "1610"));
        assertThat(afterP1.status()).isEqualTo(Status.ACTIVE);

        MissionState unlockedAll = applied(afterP1, new InspectItem("ev-3"));
        assertThat(unlockedAll.unlockedStageIds()).containsExactlyInAnyOrder("stage-1", "stage-2", "stage-3");
        assertThat(unlockedAll.status()).isEqualTo(Status.ACTIVE);   // ο γρίφος p-2 του stage-2 λείπει

        MissionState done = applied(unlockedAll, new SubmitAnswer("p-2", "ALPHA"));

        assertThat(done.status()).isEqualTo(Status.COMPLETED);
        assertThat(done.unlockedStageIds()).containsExactlyInAnyOrder("stage-1", "stage-2", "stage-3");
    }

    @Test
    void missionStaysActiveWhileSomeFinalStageIsStillLocked() {
        MissionState updated = applied(initial(), new InspectItem("ev-3"));

        assertThat(updated.unlockedStageIds()).contains("stage-3").doesNotContain("stage-2");
        assertThat(updated.status()).isEqualTo(Status.ACTIVE);
    }

    @Test
    void missionCompletesWhenCombineUnlocksTheLastFinalStage() {
        MissionState stored = new MissionState(
                Set.of("ev-1", "ev-2", "ev-3"), Set.of("stage-1", "stage-3"), Set.of("p-1", "p-2"), Status.ACTIVE);

        MissionState updated = applied(stored, new CombineEvidence("ev-1", "ev-2"));

        assertThat(updated.unlockedStageIds()).containsExactlyInAnyOrder("stage-1", "stage-2", "stage-3");
        assertThat(updated.status()).isEqualTo(Status.COMPLETED);
    }

    @Test
    void completedMissionRejectsFurtherActions() {
        MissionState done = applied(applied(applied(initial(), new SubmitAnswer("p-1", "1610")),
                new InspectItem("ev-3")), new SubmitAnswer("p-2", "ALPHA"));
        assertThat(done.status()).isEqualTo(Status.COMPLETED);

        assertRejected(engine.apply(definition, done, new SubmitAnswer("p-1", "1610")),
                RejectionReason.MISSION_NOT_ACTIVE);
    }

    @Test
    void missionWithoutRequiresAllRuleNeverCompletes() {
        MissionDefinition noFinalStage = lockedStageDefinition();
        MissionState state = engine.initialState(noFinalStage);

        ApplyResult result = engine.apply(noFinalStage, state, new SubmitAnswer("p-open", "A"));

        assertThat(result).isInstanceOf(Applied.class);
        assertThat(((Applied) result).newState().status()).isEqualTo(Status.ACTIVE);
    }

    // ---------- Ανενεργή αποστολή και μη έγκυρες είσοδοι ----------

    @Test
    void applyRejectsEveryActionWhenMissionIsCompleted() {
        MissionState completed = new MissionState(
                Set.of("ev-1", "ev-2"), Set.of("stage-1", "stage-2"), Set.of("p-1", "p-2"), Status.COMPLETED);

        assertRejected(engine.apply(definition, completed, new SubmitAnswer("p-1", "1610")),
                RejectionReason.MISSION_NOT_ACTIVE);
        assertRejected(engine.apply(definition, completed, new InspectItem("ev-3")),
                RejectionReason.MISSION_NOT_ACTIVE);
        assertRejected(engine.apply(definition, completed, new CombineEvidence("ev-1", "ev-2")),
                RejectionReason.MISSION_NOT_ACTIVE);
    }

    @Test
    void applyRejectsNullArguments() {
        SubmitAnswer action = new SubmitAnswer("p-1", "1610");

        assertRejected(engine.apply(null, initial(), action), RejectionReason.INVALID_INPUT);
        assertRejected(engine.apply(definition, null, action), RejectionReason.INVALID_INPUT);
        assertRejected(engine.apply(definition, initial(), null), RejectionReason.INVALID_INPUT);
    }

    @Test
    void applyRejectsUnsupportedActionType() {
        assertRejected(engine.apply(definition, initial(), new Action() { }),
                RejectionReason.UNSUPPORTED_ACTION);
    }

    @Test
    void rejectedActionDoesNotChangeTheState() {
        MissionState before = initial();

        engine.apply(definition, before, new SubmitAnswer("p-1", "WRONG"));
        engine.apply(definition, before, new CombineEvidence("ev-1", "ev-2"));
        engine.apply(definition, before, new InspectItem("ev-2"));

        assertThat(before).isEqualTo(initial());
    }

    @Test
    void appliedActionDoesNotChangeThePreviousState() {
        MissionState before = initial();

        applied(before, new SubmitAnswer("p-1", "1610"));

        assertThat(before).isEqualTo(initial());
    }

    @Test
    void sameEngineServesDifferentMissions() {
        MissionDefinition other = lockedStageDefinition();

        MissionState first = applied(initial(), new SubmitAnswer("p-1", "1610"));
        MissionState second = engine.initialState(other);

        assertThat(first.solvedPuzzleIds()).containsExactly("p-1");
        assertThat(second.unlockedStageIds()).containsExactly("stage-open");
        assertThat(engine.apply(other, second, new SubmitAnswer("p-open", "A"))).isInstanceOf(Applied.class);
    }

    // ---------- canPerform ----------

    @Test
    void canPerformChecksPuzzleConditionsButNotTheAnswer() {
        MissionState state = initial();

        assertThat(engine.canPerform(definition, state, new SubmitAnswer("p-1", "1610"))).isTrue();
        assertThat(engine.canPerform(definition, state, new SubmitAnswer("p-1", "WRONG"))).isTrue();
        assertThat(engine.canPerform(definition, state, new SubmitAnswer("p-2", "ALPHA"))).isFalse();
        assertThat(engine.canPerform(definition, state, new SubmitAnswer("p-99", "x"))).isFalse();
    }

    @Test
    void canPerformChecksInspectAndCombine() {
        MissionState state = initial();
        MissionState stored = new MissionState(Set.of("ev-1", "ev-2"), Set.of("stage-1"), Set.of(), Status.ACTIVE);

        assertThat(engine.canPerform(definition, state, new InspectItem("ev-3"))).isTrue();
        assertThat(engine.canPerform(definition, state, new InspectItem("ev-2"))).isFalse();
        assertThat(engine.canPerform(definition, state, new CombineEvidence("ev-1", "ev-2"))).isFalse();
        assertThat(engine.canPerform(definition, stored, new CombineEvidence("ev-1", "ev-2"))).isTrue();
    }

    @Test
    void canPerformIsFalseForCompletedMissionNullsAndUnsupportedAction() {
        MissionState completed = new MissionState(Set.of(), Set.of(), Set.of("p-1", "p-2"), Status.COMPLETED);
        SubmitAnswer action = new SubmitAnswer("p-1", "1610");

        assertThat(engine.canPerform(definition, completed, action)).isFalse();
        assertThat(engine.canPerform(null, initial(), action)).isFalse();
        assertThat(engine.canPerform(definition, null, action)).isFalse();
        assertThat(engine.canPerform(definition, initial(), null)).isFalse();
        assertThat(engine.canPerform(definition, initial(), new Action() { })).isFalse();
    }
}
