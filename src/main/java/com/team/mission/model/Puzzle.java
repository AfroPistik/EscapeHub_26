package com.team.mission.model;

import java.util.Set;

public record Puzzle(
        String id,
        String description,
        String solution,
        String puzzleType,
        Set<String> prerequisitePuzzleIds,
        String answerTemplate
) {

    /** Για γρίφους που δεν χρειάζονται answerTemplate (όλοι εκτός από τους external-lookup). */
    public Puzzle(String id, String description, String solution, String puzzleType,
                  Set<String> prerequisitePuzzleIds) {
        this(id, description, solution, puzzleType, prerequisitePuzzleIds, null);
    }
}