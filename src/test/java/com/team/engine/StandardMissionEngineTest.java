
package com.team.engine;

import com.team.mission.api.*;
import com.team.mission.engine.StandardMissionEngine;
import com.team.mission.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StandardMissionEngineTest {

    private MissionEngine engine;

    @BeforeEach
    void setUp() {
        engine = new StandardMissionEngine();
    }

    private MissionDefinition sampleDefinition() {
        var evInitial = new Evidence("ev-init", "Αρχική Σημείωση", true, "LOCAL_TEXT", null, "Κείμενο 1");
        var evFree = new Evidence("ev-free", "Ελεύθερο Στοιχείο", true, "LOCAL_TEXT", null, "Κείμενο 2");
        var evLocked = new Evidence("ev-locked", "Κλειδωμένο Στοιχείο", true, "LOCAL_TEXT", null, "Κείμενο 3");
        var evExtra = new Evidence("ev-extra", "Δεύτερο Στοιχείο", true, "LOCAL_TEXT", null, "Κείμενο 4");

        var stage1 = new Stage("stage-1", "Είσοδος", Set.of("p1"), Set.of());
        var stage2 = new Stage("stage-2", "Κρύπτη", Set.of("p2"), Set.of());
        var stageCombined = new Stage("stage-3", "Μυστικό Δωμάτιο", Set.of(), Set.of());

        var p1 = new Puzzle("p1", "Γρίφος 1", "1610", "TEXT_ANSWER", Set.of());
        var p2 = new Puzzle("p2", "Γρίφος 2", "BYRON", "TEXT_ANSWER", Set.of("p1"));
        var pOrphan = new Puzzle("p-orphan", "Ανεξάρτητος Γρίφος", "FREE", "TEXT_ANSWER", Set.of());

        var revealRule = new RevealWhen("r-reveal", "p1", "ev-locked");
        var unlockStage2 = new RequiresAll("r-unlock-2", "stage-2", Set.of("ev-locked"));
        var combineRule = new RequiresAll("r-combine", "stage-3", Set.of("ev-init", "ev-free"));

        return new MissionDefinition(
                "villa-diodati",
                "Villa Diodati",
                "Περιγραφή αποστολής",
                Set.of(evInitial, evFree, evLocked, evExtra),
                Set.of(stage1, stage2, stageCombined),
                Set.of(p1, p2, pOrphan),
                Set.of(revealRule, unlockStage2, combineRule),
                Set.of("stage-1"),
                Set.of("ev-init")
        );
    }

    @Test
    void initialStateCreationAndNullCheck() {
        assertThatThrownBy(() -> engine.initialState(null))
                .isInstanceOf(NullPointerException.class);

        MissionState state = engine.initialState(sampleDefinition());
        assertThat(state.status()).isEqualTo(Status.ACTIVE);
        assertThat(state.revealedEvidenceIds()).containsExactly("ev-init");
        assertThat(state.unlockedStageIds()).containsExactly("stage-1");
        assertThat(state.solvedPuzzleIds()).isEmpty();
    }

    @Test
    void rejectsNullInputsAndInactiveMission() {
        var def = sampleDefinition();
        var state = engine.initialState(def);
        var action = new InspectItem("ev-free");

        assertRejected(engine.apply(null, state, action), RejectionReason.INVALID_INPUT);
        assertRejected(engine.apply(def, null, action), RejectionReason.INVALID_INPUT);
        assertRejected(engine.apply(def, state, null), RejectionReason.INVALID_INPUT);
        assertThat(engine.canPerform(def, state, null)).isFalse();

        var completedState = new MissionState(Set.of(), Set.of(), Set.of(), Status.COMPLETED);
        assertRejected(engine.apply(def, completedState, action), RejectionReason.MISSION_NOT_ACTIVE);
    }

    @Test
    void submitAnswerFullLifecycleAndRejections() {
        var def = sampleDefinition();
        var state = engine.initialState(def);

        // Άγνωστος γρίφος
        assertRejected(engine.apply(def, state, new SubmitAnswer("unknown", "1610")),
                RejectionReason.PUZZLE_NOT_FOUND);

        // Λύση p2 χωρίς προαπαιτούμενο p1
        assertRejected(engine.apply(def, state, new SubmitAnswer("p2", "BYRON")),
                RejectionReason.PREREQUISITE_NOT_SOLVED);

        // Λάθος απάντηση & null απάντηση
        assertRejected(engine.apply(def, state, new SubmitAnswer("p1", "9999")),
                RejectionReason.INCORRECT_ANSWER);
        assertRejected(engine.apply(def, state, new SubmitAnswer("p1", null)),
                RejectionReason.INCORRECT_ANSWER);

        // Σωστή απάντηση με κενά & πεζά/κεφαλαία -> ξεκλειδώνει ev-locked & stage-2
        assertThat(engine.canPerform(def, state, new SubmitAnswer("p1", " 1610 "))).isTrue();
        ApplyResult res = engine.apply(def, state, new SubmitAnswer("p1", " 1610 "));
        assertThat(res).isInstanceOf(Applied.class);
        MissionState next = ((Applied) res).newState();
        assertThat(next.solvedPuzzleIds()).containsExactly("p1");
        assertThat(next.revealedEvidenceIds()).containsExactlyInAnyOrder("ev-init", "ev-locked");
        assertThat(next.unlockedStageIds()).containsExactlyInAnyOrder("stage-1", "stage-2");
    
        // Ήδη λυμένος γρίφος
        assertRejected(engine.apply(def, next, new SubmitAnswer("p1", "1610")),
                RejectionReason.PUZZLE_ALREADY_SOLVED);

        // Γρίφος σε κλειδωμένο στάδιο (p1 λυμένος, αλλά stage-2 κλειδωμένο)
        var lockedStageState = new MissionState(Set.of("ev-init"), Set.of("stage-1"), Set.of("p1"), Status.ACTIVE);
        assertRejected(engine.apply(def, lockedStageState, new SubmitAnswer("p2", "BYRON")),
                RejectionReason.STAGE_LOCKED);

        // Ανεξάρτητος γρίφος χωρίς στάδιο (owningStageIds empty)
        ApplyResult orphanRes = engine.apply(def, state, new SubmitAnswer("p-orphan", "free"));
        assertThat(orphanRes).isInstanceOf(Applied.class);
    }

    @Test
    void inspectItemLifecycleAndRejections() {
        var def = sampleDefinition();
        var state = engine.initialState(def);

        // Ανύπαρκτο στοιχείο
        assertRejected(engine.apply(def, state, new InspectItem("ev-missing")),
                RejectionReason.EVIDENCE_NOT_FOUND);

        // Ήδη αποκαλυμμένο
        assertRejected(engine.apply(def, state, new InspectItem("ev-init")),
                RejectionReason.ALREADY_REVEALED);

        // Κλειδωμένο από άλυτο γρίφο (RevealWhen)
        assertRejected(engine.apply(def, state, new InspectItem("ev-locked")),
                RejectionReason.EVIDENCE_LOCKED);

        // Επιτυχές inspect ελεύθερου στοιχείου
        ApplyResult res = engine.apply(def, state, new InspectItem("ev-free"));
        assertThat(res).isInstanceOf(Applied.class);

      assertThat(((Applied) res).newState().revealedEvidenceIds())
                .containsExactlyInAnyOrder("ev-init", "ev-free")
    }

    @Test
    void combineEvidenceLifecycleAndRejections() {
        var def = sampleDefinition();
        var state = engine.initialState(def);

        // Λιγότερα από 2 στοιχεία
        assertRejected(engine.apply(def, state, new CombineEvidence(Set.of("ev-init"))),
                RejectionReason.INSUFFICIENT_EVIDENCE);

        // Μη αποκαλυμμένο στοιχείο
        assertRejected(engine.apply(def, state, new CombineEvidence(Set.of("ev-init", "ev-free"))),
                RejectionReason.EVIDENCE_NOT_REVEALED);

        // Αποκάλυψη ev-free και ev-extra
        var stateWithRevealed = new MissionState(
                Set.of("ev-init", "ev-free", "ev-extra"),
                Set.of("stage-1"),
                Set.of(),
                Status.ACTIVE
        );

        // Άκυρος συνδυασμός (δεν ταιριάζει κανένας κανόνας)
        assertRejected(engine.apply(def, stateWithRevealed, new CombineEvidence(Set.of("ev-init", "ev-extra"))),
                RejectionReason.INVALID_COMBINATION);

        // Έγκυρος συνδυασμός -> ξεκλειδώνει stage-3
        ApplyResult combined = engine.apply(def, stateWithRevealed, new CombineEvidence(Set.of("ev-init", "ev-free")));
        assertThat(combined).isInstanceOf(Applied.class);
        MissionState afterCombine = ((Applied) combined).newState();
        assertThat(afterCombine.unlockedStageIds()).containsExactlyInAnyOrder("stage-1", "stage-3");

        // Επανάληψη συνδυασμού όταν το στάδιο είναι ήδη ξεκλείδωτο
        assertRejected(engine.apply(def, afterCombine, new CombineEvidence(Set.of("ev-init", "ev-free"))),
                RejectionReason.STAGE_ALREADY_UNLOCKED);
    }

    private void assertRejected(ApplyResult result, RejectionReason expectedReason) {
        assertThat(result).isInstanceOf(Rejected.class);
        assertThat(((Rejected) result).reason()).isEqualTo(expectedReason);
    }
}

