
package com.team.mission.engine;

import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.InspectItem;
import com.team.mission.api.MissionEngine;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RequiresAll;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Rule;
import com.team.mission.model.Status;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

@Component
public class StandardMissionEngine implements MissionEngine {

    private MissionDefinition definition;

    public StandardMissionEngine() {
    }

    public StandardMissionEngine(MissionDefinition definition) {
        this.definition = definition;
    }

    @Override
    public MissionState initialState(MissionDefinition definition) {
        this.definition = definition;
        return new MissionState(
                Set.copyOf(definition.initialRevealedEvidenceIds()),
                Set.copyOf(definition.initialUnlockedStageIds()),
                Set.of(),
                Status.ACTIVE
        );
    }

    @Override
    public ApplyResult apply(MissionState state, Action action) {
        if (state == null || action == null) {
            return new Rejected("State and action must not be null");
        }
        if (state.status() != Status.ACTIVE) {
            return new Rejected("Mission is not active");
        }
        if (definition == null) {
            return new Rejected("Mission definition is not initialized");
        }

        if (action instanceof SubmitAnswer submitAnswer) {
            return handleSubmitAnswer(state, submitAnswer);
        }
        if (action instanceof InspectItem inspectItem) {
            return handleInspectItem(state, inspectItem);
        }
        if (action instanceof CombineEvidence combineEvidence) {
            return handleCombineEvidence(state, combineEvidence);
        }
        return new Rejected("Unsupported action type");
    }

    @Override
    public boolean canPerform(MissionState state, Action action) {
        return state != null && state.status() == Status.ACTIVE;
    }

    private ApplyResult handleSubmitAnswer(MissionState state, SubmitAnswer action) {
        Optional<Puzzle> puzzleOpt = definition.puzzles().stream()
                .filter(p -> p.id().equals(action.puzzleId()))
                .findFirst();

        if (puzzleOpt.isEmpty()) {
            return new Rejected("Puzzle not found: " + action.puzzleId());
        }

        Puzzle puzzle = puzzleOpt.get();
        if (state.solvedPuzzleIds().contains(puzzle.id())) {
            return new Rejected("Puzzle already solved: " + puzzle.id());
        }
        if (!state.solvedPuzzleIds().containsAll(puzzle.prerequisitePuzzleIds())) {
            return new Rejected("Prerequisite puzzles not solved");
        }
        if (!isPuzzleAccessible(state, puzzle.id())) {
            return new Rejected("Puzzle stage is locked");
        }
        if (action.answer() == null || !puzzle.solution().trim().equalsIgnoreCase(action.answer().trim())) {
            return new Rejected("Incorrect answer");
        }

        Set<String> revealed = new HashSet<>(state.revealedEvidenceIds());
        Set<String> unlocked = new HashSet<>(state.unlockedStageIds());
        Set<String> solved = new HashSet<>(state.solvedPuzzleIds());
        solved.add(puzzle.id());

        evaluateRules(revealed, unlocked, solved);

        Status nextStatus = (!definition.puzzles().isEmpty()
                && solved.size() == definition.puzzles().size())
                ? Status.COMPLETED
                : Status.ACTIVE;

        return new Applied(new MissionState(
                Set.copyOf(revealed),
                Set.copyOf(unlocked),
                Set.copyOf(solved),
                nextStatus
        ));
    }

    private ApplyResult handleInspectItem(MissionState state, InspectItem action) {
        Optional<Evidence> evidenceOpt = definition.evidences().stream()
                .filter(e -> e.id().equals(action.itemId()))
                .findFirst();

        if (evidenceOpt.isEmpty()) {
            return new Rejected("Evidence not found: " + action.itemId());
        }

        String evidenceId = evidenceOpt.get().id();
        boolean gatedByUnsolvedPuzzle = definition.rules().stream()
                .filter(RevealWhen.class::isInstance)
                .map(RevealWhen.class::cast)
                .filter(r -> r.targetEvidenceId().equals(evidenceId))
                .anyMatch(r -> !state.solvedPuzzleIds().contains(r.conditionPuzzleId()));

        if (gatedByUnsolvedPuzzle && !state.revealedEvidenceIds().contains(evidenceId)) {
            return new Rejected("Evidence is locked: " + evidenceId);
        }

        Set<String> revealed = new HashSet<>(state.revealedEvidenceIds());
        Set<String> unlocked = new HashSet<>(state.unlockedStageIds());
        Set<String> solved = new HashSet<>(state.solvedPuzzleIds());
        revealed.add(evidenceId);

        evaluateRules(revealed, unlocked, solved);

        return new Applied(new MissionState(
                Set.copyOf(revealed),
                Set.copyOf(unlocked),
                Set.copyOf(solved),
                state.status()
        ));
    }

    private ApplyResult handleCombineEvidence(MissionState state, CombineEvidence action) {
        Set<String> selected = action.evidenceIds();
        if (selected.size() < 2) {
            return new Rejected("At least two evidence items are required");
        }
        if (!state.revealedEvidenceIds().containsAll(selected)) {
            return new Rejected("Cannot combine unrevealed evidence");
        }

        Optional<RequiresAll> matchingRule = definition.rules().stream()
                .filter(RequiresAll.class::isInstance)
                .map(RequiresAll.class::cast)
                .filter(rule -> !rule.requiredEvidenceIds().isEmpty()
                        && selected.containsAll(rule.requiredEvidenceIds()))
                .findFirst();

        if (matchingRule.isEmpty()) {
            return new Rejected("Selected evidence cannot be combined");
        }

        Set<String> revealed = new HashSet<>(state.revealedEvidenceIds());
        Set<String> unlocked = new HashSet<>(state.unlockedStageIds());
        Set<String> solved = new HashSet<>(state.solvedPuzzleIds());
        unlocked.add(matchingRule.get().targetStageId());

        evaluateRules(revealed, unlocked, solved);

        return new Applied(new MissionState(
                Set.copyOf(revealed),
                Set.copyOf(unlocked),
                Set.copyOf(solved),
                state.status()
        ));
    }

    private boolean isPuzzleAccessible(MissionState state, String puzzleId) {
        boolean assignedToAnyStage = definition.stages().stream()
                .anyMatch(stage -> stage.requiredPuzzleIds().contains(puzzleId));
        if (!assignedToAnyStage) {
            return true;
        }
        return definition.stages().stream()
                .filter(stage -> stage.requiredPuzzleIds().contains(puzzleId))
                .anyMatch(stage -> state.unlockedStageIds().contains(stage.id()));
    }

    private void evaluateRules(Set<String> revealed, Set<String> unlocked, Set<String> solved) {
        boolean changed;
        do {
            changed = false;
            for (Rule rule : definition.rules()) {
                if (rule instanceof RevealWhen revealWhen) {
                    if (solved.contains(revealWhen.conditionPuzzleId())
                            && revealed.add(revealWhen.targetEvidenceId())) {
                        changed = true;
                    }
                } else if (rule instanceof RequiresAll requiresAll) {
                    if (requiresAll.missingEvidence(revealed).isEmpty()
                            && unlocked.add(requiresAll.targetStageId())) {
                        changed = true;
                    }
                }
            }
        } while (changed);
    }
}

