
package com.team.mission.engine;

import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.InspectItem;
import com.team.mission.api.MissionEngine;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;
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
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Default implementation of {@link MissionEngine}.
 *
 * <p>Supports stateless per-call execution via {@link #apply(MissionDefinition, MissionState, Action)}
 * as well as mission-bound instances via {@link #StandardMissionEngine(MissionDefinition)}.
 * {@link RevealWhen} rules are evaluated automatically when puzzles are solved, whereas
 * {@link RequiresAll} stage-unlock rules are triggered explicitly via {@link CombineEvidence}
 * (aligned with E3-S4 and E7-S5). {@link InspectItem} checks {@link RevealWhen} locks, as
 * {@link Evidence} in E3-S1 does not carry a parent stage identifier.</p>
 */
@Component
public class StandardMissionEngine implements MissionEngine {

    private final MissionDefinition definition;

    public StandardMissionEngine() {
        this.definition = null;
    }

    public StandardMissionEngine(MissionDefinition definition) {
        this.definition = Objects.requireNonNull(definition, "Mission definition must not be null");
    }

    @Override
    public MissionState initialState(MissionDefinition definition) {
        Objects.requireNonNull(definition, "Mission definition must not be null");
        return new MissionState(
                Set.copyOf(definition.initialRevealedEvidenceIds()),
                Set.copyOf(definition.initialUnlockedStageIds()),
                Set.of(),
                Status.ACTIVE
        );
    }

    @Override
    public ApplyResult apply(MissionState state, Action action) {
        return apply(this.definition, state, action);
    }

    public ApplyResult apply(MissionDefinition missionDefinition, MissionState state, Action action) {
        if (state == null || action == null) {
            return new Rejected(RejectionReason.INVALID_INPUT, "State and action must not be null");
        }
        if (state.status() != Status.ACTIVE) {
            return new Rejected(RejectionReason.MISSION_NOT_ACTIVE, "Mission is not active");
        }
        if (missionDefinition == null) {
            return new Rejected(RejectionReason.DEFINITION_NOT_INITIALIZED, "Mission definition is not provided");
        }

        if (action instanceof SubmitAnswer submitAnswer) {
            return handleSubmitAnswer(missionDefinition, state, submitAnswer);
        }
        if (action instanceof InspectItem inspectItem) {
            return handleInspectItem(missionDefinition, state, inspectItem);
        }
        if (action instanceof CombineEvidence combineEvidence) {
            return handleCombineEvidence(missionDefinition, state, combineEvidence);
        }
        return new Rejected(RejectionReason.UNSUPPORTED_ACTION, "Unsupported action type");
    }

    @Override
    public boolean canPerform(MissionState state, Action action) {
        return canPerform(this.definition, state, action);
    }

    public boolean canPerform(MissionDefinition missionDefinition, MissionState state, Action action) {
        if (missionDefinition == null || state == null || action == null || state.status() != Status.ACTIVE) {
            return false;
        }
        if (action instanceof SubmitAnswer submitAnswer) {
            return validateSubmitAnswer(missionDefinition, state, submitAnswer).isEmpty();
        }
        if (action instanceof InspectItem inspectItem) {
            return validateInspectItem(missionDefinition, state, inspectItem).isEmpty();
        }
        if (action instanceof CombineEvidence combineEvidence) {
            return findApplicableCombineRules(missionDefinition, state, combineEvidence).isPresent();
        }
        return false;
    }

    private ApplyResult handleSubmitAnswer(MissionDefinition missionDefinition, MissionState state, SubmitAnswer action) {
        Optional<Rejected> validationError = validateSubmitAnswer(missionDefinition, state, action);
        if (validationError.isPresent()) {
            return validationError.get();
        }

        Puzzle puzzle = findPuzzle(missionDefinition, action.puzzleId()).orElseThrow();
        if (action.answer() == null || !puzzle.solution().trim().equalsIgnoreCase(action.answer().trim())) {
            return new Rejected(RejectionReason.INCORRECT_ANSWER, "Incorrect answer");
        }

        Set<String> revealed = new HashSet<>(state.revealedEvidenceIds());
        Set<String> unlocked = new HashSet<>(state.unlockedStageIds());
        Set<String> solved = new HashSet<>(state.solvedPuzzleIds());
        solved.add(puzzle.id());

        evaluateRevealRules(missionDefinition, revealed, solved);

        Status nextStatus = (!missionDefinition.puzzles().isEmpty()
                && solved.size() == missionDefinition.puzzles().size())
                ? Status.COMPLETED
                : Status.ACTIVE;

        return new Applied(new MissionState(
                Set.copyOf(revealed),
                Set.copyOf(unlocked),
                Set.copyOf(solved),
                nextStatus
        ));
    }

    private Optional<Rejected> validateSubmitAnswer(MissionDefinition missionDefinition, MissionState state, SubmitAnswer action) {
        Optional<Puzzle> puzzleOpt = findPuzzle(missionDefinition, action.puzzleId());
        if (puzzleOpt.isEmpty()) {
            return Optional.of(new Rejected(RejectionReason.PUZZLE_NOT_FOUND, "Puzzle not found: " + action.puzzleId()));
        }

        Puzzle puzzle = puzzleOpt.get();
        if (state.solvedPuzzleIds().contains(puzzle.id())) {
            return Optional.of(new Rejected(RejectionReason.PUZZLE_ALREADY_SOLVED, "Puzzle already solved: " + puzzle.id()));
        }
        if (!state.solvedPuzzleIds().containsAll(puzzle.prerequisitePuzzleIds())) {
            return Optional.of(new Rejected(RejectionReason.PREREQUISITE_NOT_SOLVED, "Prerequisite puzzles not solved"));
        }
        if (!isPuzzleAccessible(missionDefinition, state, puzzle.id())) {
            return Optional.of(new Rejected(RejectionReason.STAGE_LOCKED, "Puzzle stage is locked"));
        }
        return Optional.empty();
    }

    private ApplyResult handleInspectItem(MissionDefinition missionDefinition, MissionState state, InspectItem action) {
        Optional<Rejected> validationError = validateInspectItem(missionDefinition, state, action);
        if (validationError.isPresent()) {
            return validationError.get();
        }

        String evidenceId = action.itemId();
        Set<String> revealed = new HashSet<>(state.revealedEvidenceIds());
        revealed.add(evidenceId);

        return new Applied(new MissionState(
                Set.copyOf(revealed),
                Set.copyOf(state.unlockedStageIds()),
                Set.copyOf(state.solvedPuzzleIds()),
                state.status()
        ));
    }

    private Optional<Rejected> validateInspectItem(MissionDefinition missionDefinition, MissionState state, InspectItem action) {
        Optional<Evidence> evidenceOpt = missionDefinition.evidences().stream()
                .filter(e -> e.id().equals(action.itemId()))
                .findFirst();

        if (evidenceOpt.isEmpty()) {
            return Optional.of(new Rejected(RejectionReason.EVIDENCE_NOT_FOUND, "Evidence not found: " + action.itemId()));
        }

        String evidenceId = evidenceOpt.get().id();
        if (state.revealedEvidenceIds().contains(evidenceId)) {
            return Optional.of(new Rejected(RejectionReason.ALREADY_REVEALED, "Evidence is already revealed: " + evidenceId));
        }

        boolean gatedByUnsolvedPuzzle = missionDefinition.rules().stream()
                .filter(RevealWhen.class::isInstance)
                .map(RevealWhen.class::cast)
                .filter(r -> r.targetEvidenceId().equals(evidenceId))
                .anyMatch(r -> !state.solvedPuzzleIds().contains(r.conditionPuzzleId()));

        if (gatedByUnsolvedPuzzle) {
            return Optional.of(new Rejected(RejectionReason.EVIDENCE_LOCKED, "Evidence is locked: " + evidenceId));
        }
        return Optional.empty();
    }

    private ApplyResult handleCombineEvidence(MissionDefinition missionDefinition, MissionState state, CombineEvidence action) {
        Set<String> selected = action.evidenceIds();
        if (selected.size() < 2) {
            return new Rejected(RejectionReason.INSUFFICIENT_EVIDENCE, "At least two distinct evidence items are required");
        }
        if (!state.revealedEvidenceIds().containsAll(selected)) {
            return new Rejected(RejectionReason.EVIDENCE_NOT_REVEALED, "Cannot combine unrevealed evidence");
        }

        List<RequiresAll> matchingRules = matchingRequiresAllRules(missionDefinition, selected);
        if (matchingRules.isEmpty()) {
            return new Rejected(RejectionReason.INVALID_COMBINATION, "Selected evidence cannot be combined");
        }

        Set<String> unlocked = new HashSet<>(state.unlockedStageIds());
        boolean unlockedAny = false;
        for (RequiresAll rule : matchingRules) {
            if (unlocked.add(rule.targetStageId())) {
                unlockedAny = true;
            }
        }

        if (!unlockedAny) {
            return new Rejected(RejectionReason.STAGE_ALREADY_UNLOCKED, "Target stage is already unlocked");
        }

        return new Applied(new MissionState(
                Set.copyOf(state.revealedEvidenceIds()),
                Set.copyOf(unlocked),
                Set.copyOf(state.solvedPuzzleIds()),
                state.status()
        ));
    }

    private Optional<List<RequiresAll>> findApplicableCombineRules(
            MissionDefinition missionDefinition,
            MissionState state,
            CombineEvidence action
    ) {
        Set<String> selected = action.evidenceIds();
        if (selected.size() < 2 || !state.revealedEvidenceIds().containsAll(selected)) {
            return Optional.empty();
        }
        List<RequiresAll> matching = matchingRequiresAllRules(missionDefinition, selected);
        boolean unlocksNewStage = matching.stream()
                .anyMatch(rule -> !state.unlockedStageIds().contains(rule.targetStageId()));
        return unlocksNewStage ? Optional.of(matching) : Optional.empty();
    }

    private List<RequiresAll> matchingRequiresAllRules(MissionDefinition missionDefinition, Set<String> selected) {
        return missionDefinition.rules().stream()
                .filter(RequiresAll.class::isInstance)
                .map(RequiresAll.class::cast)
                .filter(rule -> !rule.requiredEvidenceIds().isEmpty()
                        && selected.containsAll(rule.requiredEvidenceIds()))
                .toList();
    }

    private Optional<Puzzle> findPuzzle(MissionDefinition missionDefinition, String puzzleId) {
        return missionDefinition.puzzles().stream()
                .filter(p -> p.id().equals(puzzleId))
                .findFirst();
    }

    private boolean isPuzzleAccessible(MissionDefinition missionDefinition, MissionState state, String puzzleId) {
        boolean assignedToAnyStage = missionDefinition.stages().stream()
                .anyMatch(stage -> stage.requiredPuzzleIds().contains(puzzleId));
        if (!assignedToAnyStage) {
            return true;
        }
        return missionDefinition.stages().stream()
                .filter(stage -> stage.requiredPuzzleIds().contains(puzzleId))
                .anyMatch(stage -> state.unlockedStageIds().contains(stage.id()));
    }

    private void evaluateRevealRules(MissionDefinition missionDefinition, Set<String> revealed, Set<String> solved) {
        boolean changed;
        do {
            changed = false;
            for (Rule rule : missionDefinition.rules()) {
                if (rule instanceof RevealWhen revealWhen
                        && solved.contains(revealWhen.conditionPuzzleId())
                        && revealed.add(revealWhen.targetEvidenceId())) {
                    changed = true;
                }
            }
        } while (changed);
    }
}

