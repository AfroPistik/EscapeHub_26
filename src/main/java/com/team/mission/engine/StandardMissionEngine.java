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
import com.team.mission.model.Status;
import org.springframework.stereotype.Component;
import com.team.mission.api.RevealedEvidenceFilter;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Προεπιλεγμένη υλοποίηση του {@link MissionEngine} (E3-S2).
 *
 * <p>Η κλάση δεν κρατά κατάσταση: ο ορισμός της αποστολής δίνεται σε κάθε κλήση, άρα το
 * singleton bean εξυπηρετεί όλες τις ομάδες και δουλεύει μετά από επανεκκίνηση.</p>
 *
 * <p>Κανόνες: μετά από κάθε αλλαγή η μηχανή εφαρμόζει τα {@link RevealWhen} (αποκάλυψη
 * στοιχείων όταν λυθεί γρίφος) και τα {@link RequiresAll} (ξεκλείδωμα σταδίου όταν έχουν
 * αποκαλυφθεί όλα τα απαιτούμενα στοιχεία). Το {@link CombineEvidence} επιτρέπει ρητό
 * συνδυασμό στοιχείων και απορρίπτεται αν δεν ξεκλειδώνει κάτι νέο.</p>
 *
 * <p>Περιορισμοί: το {@link Evidence} δεν δηλώνει στάδιο, οπότε το {@link InspectItem}
 * ελέγχει μόνο τα {@link RevealWhen} (έλεγχος σταδίου στο E10-S1).</p>
 *
 * <p>Ολοκλήρωση (E9): η αποστολή γίνεται COMPLETED όταν ξεκλειδώσουν όλα τα τελικά στάδια και λυθούν οι γρίφοι τους,
 * δηλαδή τα στάδια που ξεκλειδώνουν με {@link RequiresAll} και δεν είναι ξεκλείδωτα από την αρχή
 * (ίδιος ορισμός με τον FinalStageNavigator). Αποστολή χωρίς τέτοιο στάδιο δεν ολοκληρώνεται ποτέ.
 * Όταν η αποστολή δεν είναι ACTIVE, η μηχανή απορρίπτει κάθε ενέργεια.</p>
 */
@Component
public class StandardMissionEngine implements MissionEngine {

    @Override
    public MissionState initialState(MissionDefinition definition) {
        Objects.requireNonNull(definition, "Mission definition must not be null");
        return newState(
                definition.initialRevealedEvidenceIds(),
                definition.initialUnlockedStageIds(),
                Set.of(),
                Status.ACTIVE);
    }

    @Override
    public ApplyResult apply(MissionDefinition definition, MissionState state, Action action) {
        Optional<Rejected> error = validate(definition, state, action);
        if (error.isPresent()) {
            return error.get();
        }
        if (action instanceof SubmitAnswer submitAnswer) {
            return submitAnswer(definition, state, submitAnswer);
        }
        if (action instanceof InspectItem inspectItem) {
            return inspectItem(definition, state, inspectItem);
        }
        return combineEvidence(definition, state, (CombineEvidence) action);
    }

    @Override
    public boolean canPerform(MissionDefinition definition, MissionState state, Action action) {
        return validate(definition, state, action).isEmpty();
    }

    // ---------- Έλεγχοι προϋποθέσεων (κοινοί για apply και canPerform) ----------

    private Optional<Rejected> validate(MissionDefinition definition, MissionState state, Action action) {
        if (definition == null || state == null || action == null) {
            return reject(RejectionReason.INVALID_INPUT, "Definition, state and action must not be null");
        }
        if (state.status() != Status.ACTIVE) {
            return reject(RejectionReason.MISSION_NOT_ACTIVE, "Mission is not active");
        }
        if (action instanceof SubmitAnswer submitAnswer) {
            return validateSubmitAnswer(definition, state, submitAnswer);
        }
        if (action instanceof InspectItem inspectItem) {
            return validateInspectItem(definition, state, inspectItem);
        }
        if (action instanceof CombineEvidence combineEvidence) {
            return validateCombineEvidence(definition, state, combineEvidence);
        }
        return reject(RejectionReason.UNSUPPORTED_ACTION, "Unsupported action type");
    }

    private Optional<Rejected> validateSubmitAnswer(MissionDefinition definition, MissionState state,
                                                    SubmitAnswer action) {
        Optional<Puzzle> puzzleOpt = findPuzzle(definition, action.puzzleId());
        if (puzzleOpt.isEmpty()) {
            return reject(RejectionReason.PUZZLE_NOT_FOUND, "Puzzle not found: " + action.puzzleId());
        }
        Puzzle puzzle = puzzleOpt.get();
        if (state.solvedPuzzleIds().contains(puzzle.id())) {
            return reject(RejectionReason.PUZZLE_ALREADY_SOLVED, "Puzzle already solved: " + puzzle.id());
        }
        if (!state.solvedPuzzleIds().containsAll(puzzle.prerequisitePuzzleIds())) {
            return reject(RejectionReason.PREREQUISITE_NOT_SOLVED, "Prerequisite puzzles not solved");
        }
        if (!isPuzzleAccessible(definition, state, puzzle.id())) {
            return reject(RejectionReason.STAGE_LOCKED, "Puzzle stage is locked");
        }
        return Optional.empty();
    }

    private Optional<Rejected> validateInspectItem(MissionDefinition definition, MissionState state,
                                                   InspectItem action) {
        Optional<Evidence> evidenceOpt = definition.evidences().stream()
                .filter(e -> e.id().equals(action.itemId()))
                .findFirst();
        if (evidenceOpt.isEmpty()) {
            return reject(RejectionReason.EVIDENCE_NOT_FOUND, "Evidence not found: " + action.itemId());
        }
        String evidenceId = evidenceOpt.get().id();
        if (state.revealedEvidenceIds().contains(evidenceId)) {
            return reject(RejectionReason.ALREADY_REVEALED, "Evidence is already revealed: " + evidenceId);
        }
        boolean isRevealed = RevealedEvidenceFilter.isRevealConditionMet(definition, state, evidenceId);
        if (!isRevealed) {
            return reject(RejectionReason.EVIDENCE_LOCKED, "Evidence is locked: " + evidenceId);

        }
        return Optional.empty();
    }

    private Optional<Rejected> validateCombineEvidence(MissionDefinition definition, MissionState state,
                                                       CombineEvidence action) {
        Set<String> selected = action.evidenceIds();
        if (selected.size() < 2) {
            return reject(RejectionReason.INSUFFICIENT_EVIDENCE,
                    "At least two distinct evidence items are required");
        }
        if (!state.revealedEvidenceIds().containsAll(selected)) {
            return reject(RejectionReason.EVIDENCE_NOT_REVEALED, "Cannot combine unrevealed evidence");
        }
        List<RequiresAll> matching = matchingRules(definition, selected);
        if (matching.isEmpty()) {
            return reject(RejectionReason.INVALID_COMBINATION, "Selected evidence cannot be combined");
        }
        boolean nothingNew = matching.stream()
                .allMatch(rule -> state.unlockedStageIds().contains(rule.targetStageId()));
        if (nothingNew) {
            return reject(RejectionReason.STAGE_ALREADY_UNLOCKED, "Target stage is already unlocked");
        }
        return Optional.empty();
    }

    // ---------- Μεταβάσεις ----------

    private ApplyResult submitAnswer(MissionDefinition definition, MissionState state, SubmitAnswer action) {
        Puzzle puzzle = findPuzzle(definition, action.puzzleId()).orElseThrow();
        if (action.answer() == null || !puzzle.solution().trim().equalsIgnoreCase(action.answer().trim())) {
            return new Rejected(RejectionReason.INCORRECT_ANSWER, "Incorrect answer");
        }
        Set<String> solved = new HashSet<>(state.solvedPuzzleIds());
        solved.add(puzzle.id());
        Set<String> revealed = new HashSet<>(state.revealedEvidenceIds());
        Set<String> unlocked = new HashSet<>(state.unlockedStageIds());
        applyRevealRules(definition, solved, revealed);
        applyUnlockRules(definition, revealed, unlocked);
        return new Applied(newState(revealed, unlocked, solved, statusAfter(definition, unlocked, solved, state.status())));
    }

    private ApplyResult inspectItem(MissionDefinition definition, MissionState state, InspectItem action) {
        Set<String> revealed = new HashSet<>(state.revealedEvidenceIds());
        revealed.add(action.itemId());
        Set<String> unlocked = new HashSet<>(state.unlockedStageIds());
        applyUnlockRules(definition, revealed, unlocked);
        return new Applied(newState(
                revealed, unlocked, state.solvedPuzzleIds(),
                statusAfter(definition, unlocked, state.solvedPuzzleIds(), state.status())));
    }

    private ApplyResult combineEvidence(MissionDefinition definition, MissionState state, CombineEvidence action) {
        Set<String> unlocked = new HashSet<>(state.unlockedStageIds());
        for (RequiresAll rule : matchingRules(definition, action.evidenceIds())) {
            unlocked.add(rule.targetStageId());
        }
        return new Applied(newState(
                state.revealedEvidenceIds(), unlocked, state.solvedPuzzleIds(),
                statusAfter(definition, unlocked, state.solvedPuzzleIds(), state.status())));
    }

    // ---------- Κανόνες και βοηθητικά ----------

    /** RevealWhen: αποκαλύπτει στοιχεία όταν έχει λυθεί ο γρίφος-συνθήκη. */
    private void applyRevealRules(MissionDefinition definition, Set<String> solved, Set<String> revealed) {
        definition.rules().stream()
                .filter(RevealWhen.class::isInstance)
                .map(RevealWhen.class::cast)
                .filter(rule -> solved.contains(rule.conditionPuzzleId()))
                .forEach(rule -> revealed.add(rule.targetEvidenceId()));
    }

    /** RequiresAll: ξεκλειδώνει στάδιο όταν έχουν αποκαλυφθεί όλα τα απαιτούμενα στοιχεία. */
    private void applyUnlockRules(MissionDefinition definition, Set<String> revealed, Set<String> unlocked) {
        definition.rules().stream()
                .filter(RequiresAll.class::isInstance)
                .map(RequiresAll.class::cast)
                .filter(rule -> !rule.requiredEvidenceIds().isEmpty()
                        && revealed.containsAll(rule.requiredEvidenceIds()))
                .forEach(rule -> unlocked.add(rule.targetStageId()));
    }

    /**
     * Ολοκλήρωση αποστολής: COMPLETED όταν έχουν ξεκλειδώσει όλα τα τελικά στάδια, δηλαδή οι στόχοι
     * των {@link RequiresAll} που δεν είναι ξεκλείδωτοι από την αρχή (ίδιος ορισμός με τον
     * FinalStageNavigator), και έχουν λυθεί οι γρίφοι που απαιτούν αυτά τα στάδια.
     * Στάδιο χωρίς γρίφους (όπως το final-archive της villa-diodati) ολοκληρώνει την αποστολή
     * μόλις ξεκλειδώσει. Αν η αποστολή δεν έχει τέτοιο στάδιο, δεν ολοκληρώνεται ποτέ.
     */
    private Status statusAfter(MissionDefinition definition, Set<String> unlocked, Set<String> solved,
                               Status current) {
        Set<String> finalStageIds = definition.rules().stream()
                .filter(RequiresAll.class::isInstance)
                .map(RequiresAll.class::cast)
                .map(RequiresAll::targetStageId)
                .filter(stageId -> !definition.initialUnlockedStageIds().contains(stageId))
                .collect(Collectors.toSet());
        if (finalStageIds.isEmpty() || !unlocked.containsAll(finalStageIds)) {
            return current;
        }
        boolean finalPuzzlesSolved = definition.stages().stream()
                .filter(stage -> finalStageIds.contains(stage.id()))
                .allMatch(stage -> solved.containsAll(stage.requiredPuzzleIds()));
        return finalPuzzlesSolved ? Status.COMPLETED : current;
    }

    private List<RequiresAll> matchingRules(MissionDefinition definition, Set<String> selected) {
        return definition.rules().stream()
                .filter(RequiresAll.class::isInstance)
                .map(RequiresAll.class::cast)
                .filter(rule -> !rule.requiredEvidenceIds().isEmpty()
                        && selected.containsAll(rule.requiredEvidenceIds()))
                .toList();
    }

    private Optional<Puzzle> findPuzzle(MissionDefinition definition, String puzzleId) {
        return definition.puzzles().stream()
                .filter(p -> p.id().equals(puzzleId))
                .findFirst();
    }

    /** Ένας γρίφος που ανήκει σε στάδιο λύνεται μόνο αν το στάδιο είναι ξεκλείδωτο. */
    private boolean isPuzzleAccessible(MissionDefinition definition, MissionState state, String puzzleId) {
        List<String> owningStageIds = definition.stages().stream()
                .filter(stage -> stage.requiredPuzzleIds().contains(puzzleId))
                .map(stage -> stage.id())
                .toList();
        return owningStageIds.isEmpty()
                || owningStageIds.stream().anyMatch(state.unlockedStageIds()::contains);
    }

    /** Η κατάσταση είναι αμετάβλητη: τα σύνολα αντιγράφονται πριν μπουν στο record. */
    private MissionState newState(Set<String> revealed, Set<String> unlocked, Set<String> solved, Status status) {
        return new MissionState(Set.copyOf(revealed), Set.copyOf(unlocked), Set.copyOf(solved), status);
    }

    private Optional<Rejected> reject(RejectionReason code, String reason) {
        return Optional.of(new Rejected(code, reason));
    }
}
