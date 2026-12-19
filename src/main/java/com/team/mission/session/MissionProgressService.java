package com.team.mission.session;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.MissionEngine;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;
import com.team.mission.api.StepAccepted;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.Status;
import com.team.puzzle.PuzzleContext;
import com.team.puzzle.PuzzleResult;
import com.team.puzzle.PuzzleTypeRegistry;
import com.team.puzzle.SequenceProgressStore;
import com.team.puzzle.SequencePuzzleType;
import com.team.user.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.team.puzzle.ExternalLookupPuzzleType;
import java.util.Set;
import java.util.stream.Collectors;

import java.util.Map;
import java.util.Optional;

/**
 * Εφαρμόζει μια ενέργεια παίκτη σε μια session: φορτώνει την κατάσταση από τη βάση,
 * καλεί τη μηχανή αποστολής και αποθηκεύει τη νέα κατάσταση μόνο αν η ενέργεια έγινε δεκτή.
 * Όταν η νέα κατάσταση είναι COMPLETED, η session ολοκληρώνεται (status και completedAt).
 * Οι γρίφοι διαδοχής (E6-S3) περνούν πρώτα βήμα-βήμα από τον {@link SequencePuzzleType}.
 */
@Service
public class MissionProgressService {

    private final MissionSessionRepository repository;
    private final MissionDefinitionProvider definitionProvider;
    private final MissionEngine engine;
    private final MissionSessionCompletionService completionService;
    private final PuzzleTypeRegistry puzzleTypes;
    private final SequenceProgressStore sequenceProgress;
    private final CurrentUserService currentUserService;

    public MissionProgressService(MissionSessionRepository repository,
                                  MissionDefinitionProvider definitionProvider,
                                  MissionEngine engine,
                                  MissionSessionCompletionService completionService,
                                  PuzzleTypeRegistry puzzleTypes,
                                  SequenceProgressStore sequenceProgress,
                                  CurrentUserService currentUserService) {
        this.repository = repository;
        this.definitionProvider = definitionProvider;
        this.engine = engine;
        this.completionService = completionService;
        this.puzzleTypes = puzzleTypes;
        this.sequenceProgress = sequenceProgress;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public ApplyResult applyAction(long sessionId, Action action) {
        // 404 αν δεν υπάρχει, 409 αν έχει ήδη ολοκληρωθεί.
        MissionSession session = completionService.requireActive(sessionId);
        MissionDefinition definition = definitionProvider.findById(session.getMissionId())
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Mission definition not found"));

        if (action instanceof SubmitAnswer submit) {
            Optional<Puzzle> sequence = findSequencePuzzle(definition, submit.puzzleId());
            if (sequence.isPresent()) {
                return applySequenceStep(sessionId, session, definition, sequence.get(), submit);
            }
            Optional<Puzzle> lookup = findExternalLookupPuzzle(definition, submit.puzzleId());
            if (lookup.isPresent()) {
                return applyExternalLookup(sessionId, session, definition, lookup.get(), submit);
            }
        }
        return applyToEngine(sessionId, session, definition, action);}

    private ApplyResult applySequenceStep(long sessionId, MissionSession session, MissionDefinition definition,
                                          Puzzle puzzle, SubmitAnswer step) {
        MissionState state = session.toState();
        // Κλειδωμένος ή ήδη λυμένος γρίφος: η μηχανή δίνει τον σωστό κωδικό και δεν αλλάζει τίποτα.
        if (!engine.canPerform(definition, state, step)) {
            return engine.apply(definition, state, step);
        }

        Map<String, Object> config = Map.of(SequencePuzzleType.SOLUTION_KEY, puzzle.solution());
        PuzzleContext context = new PuzzleContext(sessionId, currentUserService.getCurrentUserId(), puzzle.id());
        PuzzleResult result = puzzleTypes.get(SequencePuzzleType.NAME).evaluate(config, step.answer(), context);

        return switch (result) {
            // Το Rejected δεν είναι exception, άρα ο μηδενισμός της προόδου γίνεται commit.
            case WRONG -> new Rejected(RejectionReason.INCORRECT_ANSWER,
                    "Wrong step order. The sequence starts again from the beginning.");
            case PENDING -> new StepAccepted(puzzle.id(),
                    sequenceProgress.lockCompletedSteps(sessionId, puzzle.id()),
                    SequencePuzzleType.stepsOf(config).size());
            // Όλα τα βήματα σωστά: η μηχανή εφαρμόζει τους κανόνες σαν να δόθηκε η λύση.
            case SOLVED -> applyToEngine(sessionId, session, definition, new SubmitAnswer(puzzle.id(), puzzle.solution()));
        };
    }

    private ApplyResult applyToEngine(long sessionId, MissionSession session,
                                      MissionDefinition definition, Action action) {
        ApplyResult result = engine.apply(definition, session.toState(), action);

        if (result instanceof Applied applied) {
            session.updateProgress(applied.newState());
            repository.save(session);
            if (applied.newState().status() == Status.COMPLETED) {
                completionService.complete(sessionId);
            }
        }
        return result;
    }

        /**
         * Γρίφοι external-lookup (E5-S6): η απάντηση κρίνεται από το snapshot μέσω του
         * {@code ExternalLookupPuzzleType} / {@code SnapshotFirstResolver}, και όχι από το puzzle.solution().
         */
        private ApplyResult applyExternalLookup(long sessionId, MissionSession session, MissionDefinition definition,
                Puzzle puzzle, SubmitAnswer submit) {
            MissionState state = session.toState();
            // Κλειδωμένος, ήδη λυμένος κ.λπ.: τη σωστή απόρριψη τη δίνει η μηχανή.
            if (!engine.canPerform(definition, state, submit)) {
                return engine.apply(definition, state, submit);
            }

            Map<String, Object> config = Map.of(ExternalLookupPuzzleType.ANSWER_TEMPLATE_KEY, puzzle.answerTemplate());
            PuzzleContext context = new PuzzleContext(sessionId, currentUserService.getCurrentUserId(), puzzle.id());
            PuzzleResult result = puzzleTypes.get(ExternalLookupPuzzleType.NAME).evaluate(config, submit.answer(), context);
            if (result != PuzzleResult.SOLVED) {
                return new Rejected(RejectionReason.INCORRECT_ANSWER, "Incorrect answer");
            }

            // Η απάντηση επικυρώθηκε από το snapshot. Η μηχανή συγκρίνει ξανά με το puzzle.solution(), που
            // μπορεί να είναι null· της δίνουμε ορισμό όπου η λύση είναι η απάντηση που μόλις κρίθηκε σωστή.
            String solved = submit.answer().strip();
            MissionDefinition resolved = withSolution(definition, puzzle, solved);
            return applyToEngine(sessionId, session, resolved, new SubmitAnswer(puzzle.id(), solved));
        }

        private static MissionDefinition withSolution(MissionDefinition definition, Puzzle puzzle, String solution) {
            Set<Puzzle> puzzles = definition.puzzles().stream()
                    .map(p -> p.id().equals(puzzle.id())
                            ? new Puzzle(p.id(), p.description(), solution, p.puzzleType(),
                            p.prerequisitePuzzleIds(), p.answerTemplate())
                            : p)
                    .collect(Collectors.toUnmodifiableSet());
            return new MissionDefinition(definition.id(), definition.title(), definition.description(),
                    definition.evidences(), definition.stages(), puzzles, definition.rules(),
                    definition.initialUnlockedStageIds(), definition.initialRevealedEvidenceIds());
        }

        // Μόνο γρίφοι external-lookup με answerTemplate. Όσοι έχουν ρητή λύση χωρίς template μένουν στη μηχανή.
        private Optional<Puzzle> findExternalLookupPuzzle(MissionDefinition definition, String puzzleId) {
            return definition.puzzles().stream()
                    .filter(p -> p.id().equals(puzzleId))
                    .filter(p -> ExternalLookupPuzzleType.NAME.equalsIgnoreCase(p.puzzleType()))
                    .filter(p -> p.answerTemplate() != null && !p.answerTemplate().isBlank())
                    .findFirst();
        }

    private Optional<Puzzle> findSequencePuzzle(MissionDefinition definition, String puzzleId) {
        return definition.puzzles().stream()
                .filter(p -> p.id().equals(puzzleId))
                .filter(p -> SequencePuzzleType.NAME.equalsIgnoreCase(p.puzzleType()))
                .findFirst();
    }
}

