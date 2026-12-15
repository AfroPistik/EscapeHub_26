package com.team.mission.engine;

import com.team.mission.api.Action;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.fixture.FinalPuzzleFixture;
import com.team.mission.fixture.MissionRunner;
import com.team.mission.fixture.MissionRunner.Run;
import com.team.mission.model.MissionDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.team.mission.fixture.FinalPuzzleFixture.P_FINAL;
import static com.team.mission.fixture.VillaDiodatiFixture.*;
import static org.assertj.core.api.Assertions.assertThat;

/** E3-S5: ίδια αποστολή, διαφορετικές σειρές διαδρομών, ίδια τελική κατάσταση. */
class VillaDiodatiOrderTest {

    private final StandardMissionEngine engine = new StandardMissionEngine();
    private final MissionDefinition definition = FinalPuzzleFixture.definition();
    private final MissionRunner runner = new MissionRunner(engine, definition);

    private static SubmitAnswer answer(String puzzleId) {
        return new SubmitAnswer(puzzleId, FinalPuzzleFixture.answerFor(puzzleId));
    }

    /** Οι διαδρομές με τη δοσμένη σειρά και μετά το τελικό βήμα. */
    private static List<Action> fullPlaythrough(List<String> routeOrder) {
        List<Action> actions = new ArrayList<>();
        routeOrder.forEach(puzzleId -> actions.add(answer(puzzleId)));
        actions.add(answer(P_FINAL));
        return actions;
    }

    static Stream<List<String>> allOrders() {
        return Stream.of(
                List.of(P_LETTER, P_PORTRAIT, P_BOOK), List.of(P_LETTER, P_BOOK, P_PORTRAIT),
                List.of(P_PORTRAIT, P_LETTER, P_BOOK), List.of(P_PORTRAIT, P_BOOK, P_LETTER),
                List.of(P_BOOK, P_LETTER, P_PORTRAIT), List.of(P_BOOK, P_PORTRAIT, P_LETTER));
    }

    // ---------- T2: δύο (και όλες) οι σειρές ----------

    @Test
    void twoDifferentOrdersEndInTheSameFinalState() {
        Run abc = runner.run(fullPlaythrough(List.of(P_LETTER, P_PORTRAIT, P_BOOK)));   // A → B → C
        Run cab = runner.run(fullPlaythrough(List.of(P_BOOK, P_LETTER, P_PORTRAIT)));   // C → A → B

        assertThat(abc.rejections()).isEmpty();
        assertThat(cab.rejections()).isEmpty();
        assertThat(abc.finalState()).isEqualTo(cab.finalState());

        MissionState end = abc.finalState();
        assertThat(end.solvedPuzzleIds()).containsExactlyInAnyOrder(P_LETTER, P_PORTRAIT, P_BOOK, P_FINAL);
        assertThat(end.revealedEvidenceIds())
                .containsExactlyInAnyOrder(EV_INTRO, EV_LETTER, EV_PORTRAIT, EV_BOOK);
        assertThat(end.unlockedStageIds())
                .containsExactlyInAnyOrder(STAGE_LETTER, STAGE_PORTRAIT, STAGE_BOOK, STAGE_FINAL);
    }

    @ParameterizedTest
    @MethodSource("allOrders")
    void everyOrderEndsInTheSameFinalState(List<String> order) {
        Run reference = runner.run(fullPlaythrough(List.of(P_LETTER, P_PORTRAIT, P_BOOK)));

        Run run = runner.run(fullPlaythrough(order));

        assertThat(run.rejections()).isEmpty();
        assertThat(run.finalState()).isEqualTo(reference.finalState());
    }

    // ---------- T3: πρόωρο τελικό βήμα ----------

    @Test
    void finalStepAtTheVeryStartIsRejected() {
        Run run = runner.run(List.of(answer(P_FINAL)));

        assertThat(run.rejections()).hasSize(1);
        assertThat(run.rejections().get(0).code()).isEqualTo(RejectionReason.STAGE_LOCKED);
        assertThat(run.finalState()).isEqualTo(runner.initialState());
        assertThat(engine.canPerform(definition, runner.initialState(), answer(P_FINAL))).isFalse();
    }

    @Test
    void finalStepAfterOnlyTwoRoutesIsRejected() {
        Run run = runner.run(List.of(answer(P_LETTER), answer(P_PORTRAIT), answer(P_FINAL)));

        assertThat(run.rejections()).hasSize(1);
        assertThat(run.rejections().get(0).code()).isEqualTo(RejectionReason.STAGE_LOCKED);
        assertThat(run.finalState().solvedPuzzleIds()).containsExactlyInAnyOrder(P_LETTER, P_PORTRAIT);
        assertThat(run.finalState().unlockedStageIds()).doesNotContain(STAGE_FINAL);
    }

    @Test
    void combiningAllEvidenceBeforeTheyAreRevealedIsRejected() {
        Action combineAll = new CombineEvidence(Set.of(EV_LETTER, EV_PORTRAIT, EV_BOOK));

        Run run = runner.run(List.of(combineAll));

        assertThat(run.rejections()).hasSize(1);
        assertThat(run.rejections().get(0).code()).isEqualTo(RejectionReason.EVIDENCE_NOT_REVEALED);
        assertThat(run.finalState()).isEqualTo(runner.initialState());
    }

    @Test
    void rejectedPrematureAttemptsDoNotChangeTheOutcome() {
        Run reference = runner.run(fullPlaythrough(List.of(P_LETTER, P_PORTRAIT, P_BOOK)));

        Run run = runner.run(List.of(
                answer(P_FINAL),                    // πρόωρο: απορρίπτεται
                answer(P_BOOK),
                answer(P_FINAL),                    // πρόωρο: απορρίπτεται
                answer(P_LETTER),
                answer(P_PORTRAIT),
                answer(P_FINAL)));                  // τώρα επιτρέπεται

        assertThat(run.rejections()).hasSize(2)
                .extracting(Rejected::code).containsOnly(RejectionReason.STAGE_LOCKED);
        assertThat(run.finalState()).isEqualTo(reference.finalState());
    }
}