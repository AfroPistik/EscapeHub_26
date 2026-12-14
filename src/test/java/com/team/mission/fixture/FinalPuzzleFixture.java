package com.team.mission.fixture;

import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.Stage;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

import static com.team.mission.fixture.VillaDiodatiFixture.STAGE_FINAL;

/**
 * Το VillaDiodatiFixture με έναν γρίφο μέσα στο τελικό στάδιο (το «τελικό βήμα»).
 * Ο γρίφος λύνεται μόνο αν το τελικό στάδιο έχει ξεκλειδώσει.
 */
public final class FinalPuzzleFixture {

    public static final String P_FINAL = "p-final";
    public static final String SOLUTION_FINAL = "ARCHIVE";

    private FinalPuzzleFixture() { }

    public static MissionDefinition definition() {
        MissionDefinition base = VillaDiodatiFixture.definition();

        Set<Stage> stages = base.stages().stream()
                .map(stage -> stage.id().equals(STAGE_FINAL)
                        ? new Stage(stage.id(), stage.title(), stage.connectedStageIds(), Set.of(P_FINAL))
                        : stage)
                .collect(Collectors.toSet());

        Set<Puzzle> puzzles = new HashSet<>(base.puzzles());
        puzzles.add(new Puzzle(P_FINAL, "Το τελικό αρχείο", SOLUTION_FINAL, "TEXT_ANSWER", Set.of()));

        return new MissionDefinition(
                base.id(), base.title(), base.description(),
                base.evidences(), stages, puzzles, base.rules(),
                base.initialUnlockedStageIds(), base.initialRevealedEvidenceIds());
    }

    /** Η σωστή απάντηση για οποιονδήποτε γρίφο της αποστολής (διαδρομές ή τελικός). */
    public static String answerFor(String puzzleId) {
        return P_FINAL.equals(puzzleId) ? SOLUTION_FINAL : VillaDiodatiFixture.solutionOf(puzzleId);
    }
}