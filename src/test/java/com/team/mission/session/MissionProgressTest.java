package com.team.mission.session;

import com.team.mission.api.MissionState;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MissionProgressTest {

    private static Puzzle puzzle(String id) {
        return new Puzzle(id, "description", "solution", "TEXT", Set.of());
    }

    private static MissionDefinition definitionWithPuzzles(Puzzle... puzzles) {
        return new MissionDefinition("m1", "title", "description",
                Set.of(), Set.of(), Set.of(puzzles), Set.of(), Set.of(), Set.of());
    }

    private static MissionState stateWithSolved(String... solvedIds) {
        MissionState state = mock(MissionState.class);
        when(state.solvedPuzzleIds()).thenReturn(Set.of(solvedIds));
        return state;
    }

    @Test
    void noPuzzlesSolved_gives0Percent() {
        MissionDefinition definition = definitionWithPuzzles(puzzle("p1"), puzzle("p2"));

        assertEquals(0, MissionProgress.progressPercent(definition, stateWithSolved()));
    }

    @Test
    void oneOfFourSolved_gives25Percent() {
        MissionDefinition definition = definitionWithPuzzles(
                puzzle("p1"), puzzle("p2"), puzzle("p3"), puzzle("p4"));

        assertEquals(25, MissionProgress.progressPercent(definition, stateWithSolved("p1")));
    }

    @Test
    void oneOfThreeSolved_isRoundedTo33Percent() {
        MissionDefinition definition = definitionWithPuzzles(
                puzzle("p1"), puzzle("p2"), puzzle("p3"));

        assertEquals(33, MissionProgress.progressPercent(definition, stateWithSolved("p2")));
    }

    @Test
    void allPuzzlesSolved_gives100Percent() {
        MissionDefinition definition = definitionWithPuzzles(puzzle("p1"), puzzle("p2"));

        assertEquals(100, MissionProgress.progressPercent(definition, stateWithSolved("p1", "p2")));
    }

    @Test
    void unknownSolvedIds_areNotCounted() {
        MissionDefinition definition = definitionWithPuzzles(puzzle("p1"), puzzle("p2"));

        assertEquals(50, MissionProgress.progressPercent(definition, stateWithSolved("p1", "x")));
    }

    @Test
    void missionWithoutPuzzles_gives0PercentWithoutDividingByZero() {
        MissionDefinition definition = definitionWithPuzzles();

        assertEquals(0, MissionProgress.progressPercent(definition, stateWithSolved()));
    }
}