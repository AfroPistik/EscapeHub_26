
package com.team.mission.api;

import com.team.mission.model.Puzzle;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class SequenceAndCollaborativePuzzleEvaluator {

    public boolean arePrerequisitesMet(Puzzle puzzle, Set<String> solvedPuzzleIds) {
        Objects.requireNonNull(puzzle, "Puzzle must not be null");
        Set<String> solved = solvedPuzzleIds == null ? Set.of() : solvedPuzzleIds;
        Set<String> prerequisites = puzzle.prerequisitePuzzleIds() == null ? Set.of() : puzzle.prerequisitePuzzleIds();
        return solved.containsAll(prerequisites);
    }

    public boolean evaluateSequence(Puzzle puzzle, List<String> submittedSteps, Set<String> solvedPuzzleIds) {
        Objects.requireNonNull(puzzle, "Puzzle must not be null");
        if (!"SEQUENCE".equalsIgnoreCase(puzzle.puzzleType())) {
            return false;
        }
        if (!arePrerequisitesMet(puzzle, solvedPuzzleIds) || submittedSteps == null || submittedSteps.isEmpty()) {
            return false;
        }
        String normalizedSubmission = submittedSteps.stream()
                .map(step -> step == null ? "" : step.trim().toUpperCase())
                .collect(Collectors.joining("->"));
        return puzzle.solution() != null && puzzle.solution().trim().equalsIgnoreCase(normalizedSubmission);
    }

    public boolean evaluateCollaborative(
            Puzzle puzzle,
            CollaborativeProgress progress,
            List<String> expectedPartOrder,
            Set<String> solvedPuzzleIds
    ) {
        Objects.requireNonNull(puzzle, "Puzzle must not be null");
        if (!"COLLABORATIVE".equalsIgnoreCase(puzzle.puzzleType())) {
            return false;
        }
        if (!arePrerequisitesMet(puzzle, solvedPuzzleIds) || progress == null || expectedPartOrder == null) {
            return false;
        }
        if (progress.distinctContributorCount() < 2) {
            return false;
        }
        for (String partId : expectedPartOrder) {
            if (!progress.hasPart(partId)) {
                return false;
            }
        }
        String combinedAnswer = expectedPartOrder.stream()
                .map(progress::getPartValue)
                .collect(Collectors.joining("-"));
        return puzzle.solution() != null && puzzle.solution().trim().equalsIgnoreCase(combinedAnswer);
    }

    public static final class CollaborativeProgress {
        private final Map<String, String> playerByPart = new LinkedHashMap<>();
        private final Map<String, String> valueByPart = new LinkedHashMap<>();

        public void recordContribution(String playerId, String partId, String pieceValue) {
            Objects.requireNonNull(playerId, "playerId must not be null");
            Objects.requireNonNull(partId, "partId must not be null");
            Objects.requireNonNull(pieceValue, "pieceValue must not be null");

            String normalizedPlayer = playerId.trim();
            String normalizedPart = partId.trim().toUpperCase();
            String normalizedValue = pieceValue.trim().toUpperCase();

            boolean playerUsedAnotherPart = playerByPart.entrySet().stream()
                    .anyMatch(entry -> !entry.getKey().equals(normalizedPart)
                            && entry.getValue().equals(normalizedPlayer));
            if (playerUsedAnotherPart) {
                throw new IllegalArgumentException("Same player cannot submit multiple parts of a collaborative puzzle");
            }

            playerByPart.put(normalizedPart, normalizedPlayer);
            valueByPart.put(normalizedPart, normalizedValue);
        }

        public boolean hasPart(String partId) {
            return valueByPart.containsKey(partId.trim().toUpperCase());
        }

        public String getPartValue(String partId) {
            return valueByPart.get(partId.trim().toUpperCase());
        }

        public String getContributorForPart(String partId) {
            return playerByPart.get(partId.trim().toUpperCase());
        }

        public int distinctContributorCount() {
            return (int) playerByPart.values().stream().distinct().count();
        }

        public Map<String, String> getRecordedContributors() {
            return Collections.unmodifiableMap(playerByPart);
        }
    }
}
