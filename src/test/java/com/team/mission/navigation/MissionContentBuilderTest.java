package com.team.mission.navigation;

import com.team.mission.api.MissionState;
import com.team.mission.engine.StandardMissionEngine;
import com.team.mission.fixture.VillaDiodatiFixture;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.Stage;
import com.team.mission.model.Status;
import com.team.mission.navigation.MissionContentView.PuzzleContent;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.team.mission.fixture.VillaDiodatiFixture.*;
import static org.assertj.core.api.Assertions.assertThat;

class MissionContentBuilderTest {

    private final StandardMissionEngine engine = new StandardMissionEngine();
    private final MissionDefinition definition = VillaDiodatiFixture.definition();
    private final MissionContentBuilder builder = new MissionContentBuilder();

    // Δύο γρίφοι στην ίδια διαδρομή: ο δεύτερος απαιτεί τον πρώτο.
    private static MissionDefinition chainedDefinition() {
        Puzzle first = new Puzzle("p-first", "Πρώτος γρίφος", "A", "TEXT_ANSWER", Set.of());
        Puzzle second = new Puzzle("p-second", "Δεύτερος γρίφος", "B", "TEXT_ANSWER", Set.of("p-first"));
        Stage stage = new Stage("s-chain", "Διαδρομή", Set.of(), Set.of("p-first", "p-second"));
        return new MissionDefinition("m", "M", "d", Set.of(), Set.of(stage), Set.of(first, second),
                Set.of(), Set.of("s-chain"), Set.of());
    }

    @Test
    void initialStateListsTheThreeRoutesWithTheirPuzzlesAndNotTheFinalStage() {
        MissionContentView view = builder.build(definition, engine.initialState(definition));

        assertThat(view.stages()).extracting(MissionContentView.StageContent::stageId)
                .containsExactly(STAGE_BOOK, STAGE_LETTER, STAGE_PORTRAIT);
        assertThat(view.stages()).flatExtracting(MissionContentView.StageContent::puzzles)
                .extracting(PuzzleContent::puzzleId)
                .containsExactlyInAnyOrder(P_BOOK, P_LETTER, P_PORTRAIT);
    }

    @Test
    void onlyRevealedEvidenceIsListedWithItsContent() {
        MissionContentView view = builder.build(definition, engine.initialState(definition));

        assertThat(view.evidences()).extracting(MissionContentView.EvidenceContent::evidenceId)
                .containsExactly(EV_INTRO);
        assertThat(view.evidences().get(0).content()).isEqualTo("Καλώς ήρθατε");
    }

    @Test
    void solvingAPuzzleRevealsItsEvidenceAndMarksThePuzzleSolved() {
        MissionState state = solve(engine, definition, engine.initialState(definition), P_PORTRAIT);

        MissionContentView view = builder.build(definition, state);

        assertThat(view.evidences()).extracting(MissionContentView.EvidenceContent::evidenceId)
                .containsExactlyInAnyOrder(EV_INTRO, EV_PORTRAIT);
        assertThat(view.stages()).flatExtracting(MissionContentView.StageContent::puzzles)
                .filteredOn(PuzzleContent::solved).extracting(PuzzleContent::puzzleId)
                .containsExactly(P_PORTRAIT);
    }

    @Test
    void puzzleWithUnsolvedPrerequisiteIsLockedAndHidesItsDescription() {
        MissionDefinition chained = chainedDefinition();

        MissionContentView view = builder.build(chained, engine.initialState(chained));

        List<PuzzleContent> puzzles = view.stages().get(0).puzzles();
        assertThat(puzzles).extracting(PuzzleContent::puzzleId).containsExactly("p-first", "p-second");
        PuzzleContent first = puzzles.get(0);
        PuzzleContent second = puzzles.get(1);
        assertThat(first.locked()).isFalse();
        assertThat(first.description()).isEqualTo("Πρώτος γρίφος");
        assertThat(second.locked()).isTrue();
        assertThat(second.description()).isNull();
        assertThat(second.missingPrerequisiteIds()).containsExactly("p-first");
        assertThat(second.puzzleType()).isEqualTo("TEXT_ANSWER");
    }

    @Test
    void puzzleUnlocksWhenItsPrerequisiteIsSolved() {
        MissionDefinition chained = chainedDefinition();
        MissionState state = new MissionState(Set.of(), Set.of("s-chain"), Set.of("p-first"), Status.ACTIVE);

        MissionContentView view = builder.build(chained, state);

        PuzzleContent second = view.stages().get(0).puzzles().get(1);
        assertThat(second.locked()).isFalse();
        assertThat(second.description()).isEqualTo("Δεύτερος γρίφος");
        assertThat(second.missingPrerequisiteIds()).isEmpty();
    }

    @Test
    void lockedStageIsNotListed() {
        MissionDefinition chained = chainedDefinition();
        MissionState state = new MissionState(Set.of(), Set.of(), Set.of(), Status.ACTIVE);

        assertThat(builder.build(chained, state).stages()).isEmpty();
    }
}