package com.team.mission.engine;

import com.team.mission.api.CombineEvidence;
import com.team.mission.api.InspectItem;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;
import com.team.mission.fixture.VillaDiodatiFixture;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Status;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.team.mission.fixture.VillaDiodatiFixture.*;
import static org.assertj.core.api.Assertions.assertThat;

/** E3-S4: το τελικό στάδιο ξεκλειδώνει μόνο με ευρήματα και από τις τρεις διαδρομές. */
class VillaDiodatiFinalStageTest {

    private final StandardMissionEngine engine = new StandardMissionEngine();
    private final MissionDefinition definition = VillaDiodatiFixture.definition();
    private final CombineEvidence combineAll =
            new CombineEvidence(Set.of(EV_LETTER, EV_PORTRAIT, EV_BOOK));

    @Test
    void finalStageUnlocksWhenTheThirdEvidenceIsRevealed() {
        MissionState state = engine.initialState(definition);
        for (String puzzleId : ROUTE_PUZZLES) {
            state = solve(engine, definition, state, puzzleId);
        }

        assertThat(state.revealedEvidenceIds()).contains(EV_LETTER, EV_PORTRAIT, EV_BOOK);
        assertThat(state.unlockedStageIds()).contains(STAGE_FINAL);
    }

    @Test
    void combiningUnrevealedEvidenceCannotBypassTheFinalStage() {
        MissionState state = solve(engine, definition, engine.initialState(definition), P_LETTER);
        state = solve(engine, definition, state, P_PORTRAIT);

        var result = engine.apply(definition, state, combineAll);

        assertThat(result).isInstanceOf(Rejected.class);
        assertThat(((Rejected) result).code()).isEqualTo(RejectionReason.EVIDENCE_NOT_REVEALED);
        assertThat(engine.canPerform(definition, state, combineAll)).isFalse();
    }

    @Test
    void inspectingEvidenceLockedByAnUnsolvedPuzzleIsRejected() {
        var result = engine.apply(definition, engine.initialState(definition), new InspectItem(EV_BOOK));

        assertThat(result).isInstanceOf(Rejected.class);
        assertThat(((Rejected) result).code()).isEqualTo(RejectionReason.EVIDENCE_LOCKED);
    }

    @Test
    void rejectedAttemptsDoNotChangeTheState() {
        MissionState before = solve(engine, definition, engine.initialState(definition), P_LETTER);

        engine.apply(definition, before, combineAll);
        engine.apply(definition, before, new InspectItem(EV_BOOK));

        assertThat(before).isEqualTo(solve(engine, definition, engine.initialState(definition), P_LETTER));
    }

    /**
     * E9: το τελικό στάδιο αυτής της αποστολής δεν έχει γρίφο, οπότε η αποστολή ολοκληρώνεται
     * μόλις ξεκλειδώσει (πριν: STAGE_ALREADY_UNLOCKED). Μετά την ολοκλήρωση καμία ενέργεια δεν γίνεται δεκτή.
     */
    @Test
    void missionCompletesWhenTheFinalStageUnlocksAndRejectsFurtherCombining() {
        MissionState state = engine.initialState(definition);
        for (String puzzleId : ROUTE_PUZZLES) {
            state = solve(engine, definition, state, puzzleId);
        }

        assertThat(state.unlockedStageIds()).contains(STAGE_FINAL);
        assertThat(state.status()).isEqualTo(Status.COMPLETED);

        var result = engine.apply(definition, state, combineAll);

        assertThat(result).isInstanceOf(Rejected.class);
        assertThat(((Rejected) result).code()).isEqualTo(RejectionReason.MISSION_NOT_ACTIVE);
    }
}
