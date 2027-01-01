package com.team.mission.navigation;

import com.team.mission.api.MissionState;
import com.team.mission.api.RevealedEvidenceFilter;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.Stage;
import com.team.mission.navigation.MissionContentView.EvidenceContent;
import com.team.mission.navigation.MissionContentView.PuzzleContent;
import com.team.mission.navigation.MissionContentView.StageContent;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Καθαρή λογική πάνω στον ορισμό και την κατάσταση, χωρίς βάση (όπως ο {@link RouteNavigator}).
 * Δείχνει μόνο ξεκλείδωτα στάδια που έχουν γρίφους (το τελικό στάδιο δεν έχει) και μόνο αποκαλυμμένα στοιχεία.
 */
@Component
public class MissionContentBuilder {

    public MissionContentView build(MissionDefinition definition, MissionState state) {
        Map<String, Puzzle> puzzlesById = definition.puzzles().stream()
                .collect(Collectors.toMap(Puzzle::id, Function.identity()));

        List<StageContent> stages = definition.stages().stream()
                .filter(stage -> state.unlockedStageIds().contains(stage.id()))
                .filter(stage -> !stage.requiredPuzzleIds().isEmpty())
                .sorted(Comparator.comparing(Stage::id))
                .map(stage -> stageContent(stage, puzzlesById, state))
                .toList();

        List<EvidenceContent> evidences = RevealedEvidenceFilter.filterRevealed(definition, state).stream()
                .sorted(Comparator.comparing(Evidence::id))
                .map(evidence -> new EvidenceContent(evidence.id(), evidence.title(), evidence.content()))
                .toList();

        return new MissionContentView(stages, evidences);
    }

    private StageContent stageContent(Stage stage, Map<String, Puzzle> puzzlesById, MissionState state) {
        List<PuzzleContent> puzzles = stage.requiredPuzzleIds().stream()
                .sorted()
                .map(puzzlesById::get)
                .filter(Objects::nonNull)
                .map(puzzle -> puzzleContent(puzzle, state))
                .toList();
        return new StageContent(stage.id(), stage.title(), puzzles);
    }

    private PuzzleContent puzzleContent(Puzzle puzzle, MissionState state) {
        boolean solved = state.solvedPuzzleIds().contains(puzzle.id());
        List<String> missing = puzzle.prerequisitePuzzleIds().stream()
                .filter(prerequisiteId -> !state.solvedPuzzleIds().contains(prerequisiteId))
                .sorted()
                .toList();
        boolean locked = !solved && !missing.isEmpty();
        return new PuzzleContent(puzzle.id(), puzzle.puzzleType(),
                locked ? null : puzzle.description(), solved, locked, missing);
    }
}