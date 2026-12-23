package com.team.mission.session;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.ContributionAccepted;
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
import com.team.puzzle.CollaborativeContributionStore;
import com.team.puzzle.CollaborativePuzzleType;
import com.team.puzzle.CollaborativeStatus;
import com.team.puzzle.ExternalLookupPuzzleType;
import com.team.puzzle.PuzzleContext;
import com.team.puzzle.PuzzleResult;
import com.team.puzzle.PuzzleTypeRegistry;
import com.team.puzzle.SequenceProgressStore;
import com.team.puzzle.SequencePuzzleType;
import com.team.user.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;

/**
 * Εφαρμόζει μια ενέργεια παίκτη σε μια session: φορτώνει την κατάσταση από τη βάση,
 * καλεί τη μηχανή αποστολής και αποθηκεύει τη νέα κατάσταση μόνο αν η ενέργεια έγινε δεκτή.
 * Όταν η νέα κατάσταση είναι COMPLETED, η session ολοκληρώνεται (status και completedAt).
 * Οι γρίφοι διαδοχής (E6-S3) περνούν πρώτα βήμα-βήμα από τον {@link SequencePuzzleType} και
 * οι γρίφοι συνεργασίας (E6-S4) κομμάτι-κομμάτι από τον {@link CollaborativePuzzleType}.
 */
@Service
public class MissionProgressService {

    private final MissionSessionRepository repository;
    private final MissionDefinitionProvider definitionProvider;
    private final MissionEngine engine;
    private final MissionSessionCompletionService completionService;
    private final PuzzleTypeRegistry puzzleTypes;
    private final SequenceProgressStore sequenceProgress;
    private final CollaborativeContributionStore collaborativeContributions;
    private final CurrentUserService currentUserService;

    public MissionProgressService(MissionSessionRepository repository,
                                  MissionDefinitionProvider definitionProvider,
                                  MissionEngine engine,
                                  MissionSessionCompletionService completionService,
                                  PuzzleTypeRegistry puzzleTypes,
                                  SequenceProgressStore sequenceProgress,
                                  CollaborativeContributionStore collaborativeContributions,
                                  CurrentUserService currentUserService) {
        this.repository = repository;
        this.definitionProvider = definitionProvider;
        this.engine = engine;
        this.completionService = completionService;
        this.puzzleTypes = puzzleTypes;
        this.sequenceProgress = sequenceProgress;
        this.collaborativeContributions = collaborativeContributions;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public ApplyResult applyAction(long sessionId, Action action) {
        // 404 αν δεν υπάρχει, 409 αν έχει ήδη ολοκληρωθεί.
        MissionSession session = completionService.requireActive(sessionId);
        MissionDefinition definition = definitionProvider.findById(session.getMissionId())
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Mission definition not found"));

        if (action instanceof SubmitAnswer submit) {
            Optional<Puzzle> sequence = findPuzzle(definition, submit.puzzleId(), SequencePuzzleType.NAME);
            if (sequence.isPresent()) {
                return applySequenceStep(sessionId, session, definition, sequence.get(), submit);
            }
            Optional<Puzzle> collaborative = findPuzzle(definition, submit.puzzleId(), CollaborativePuzzleType.NAME);
            if (collaborative.isPresent()) {
                return applyContribution(sessionId, session, definition, collaborative.get(), submit);
            }
            Optional<Puzzle> lookup = findPuzzle(definition, submit.puzzleId(), ExternalLookupPuzzleType.NAME)
                    .filter(p -> p.answerTemplate() != null && !p.answerTemplate().isBlank());
            if (lookup.isPresent()) {
                return applyExternalLookup(sessionId, session, definition, lookup.get(), submit);
            }
        }
        return applyToEngine(sessionId, session, definition, action);
    }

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

    private ApplyResult applyContribution(long sessionId, MissionSession session, MissionDefinition definition,
                                          Puzzle puzzle, SubmitAnswer contribution) {
        MissionState state = session.toState();
        // Κλειδωμένος ή ήδη λυμένος γρίφος: η μηχανή δίνει τον σωστό κωδικό και δεν αλλάζει τίποτα.
        if (!engine.canPerform(definition, state, contribution)) {
            return engine.apply(definition, state, contribution);
        }

        Map<String, Object> config = Map.of(CollaborativePuzzleType.SOLUTION_KEY, puzzle.solution());
        long userId = currentUserService.getCurrentUserId();
        PuzzleContext context = new PuzzleContext(sessionId, userId, puzzle.id());
        PuzzleResult result = puzzleTypes.get(CollaborativePuzzleType.NAME)
                .evaluate(config, contribution.answer(), context);

        return switch (result) {
            case WRONG -> new Rejected(RejectionReason.INCORRECT_ANSWER, "Wrong piece for this part.");
            case PENDING -> new ContributionAccepted(CollaborativeStatus.of(
                    puzzle.id(),
                    CollaborativePuzzleType.partIdsOf(config),
                    collaborativeContributions.contributions(sessionId, puzzle.id()),
                    userId,
                    false));
            // Όλα τα κομμάτια από ≥2 χρήστες: η μηχανή εφαρμόζει τους κανόνες σαν να δόθηκε η λύση.
            case SOLVED -> applyToEngine(sessionId, session, definition, new SubmitAnswer(puzzle.id(), puzzle.solution()));
        };
    }

    /** External-lookup γρίφοι (E5-S6): η απάντηση κρίνεται από το snapshot, όχι από το puzzle.solution(). */
    private ApplyResult applyExternalLookup(long sessionId, MissionSession session, MissionDefinition definition,
                                            Puzzle puzzle, SubmitAnswer submit) {
        MissionState state = session.toState();
        // Κλειδωμένος ή ήδη λυμένος γρίφος: την απόρριψη τη δίνει η μηχανή.
        if (!engine.canPerform(definition, state, submit)) {
            return engine.apply(definition, state, submit);
        }

        Map<String, Object> config = Map.of(ExternalLookupPuzzleType.ANSWER_TEMPLATE_KEY, puzzle.answerTemplate());
        PuzzleContext context = new PuzzleContext(sessionId, currentUserService.getCurrentUserId(), puzzle.id());
        PuzzleResult result = puzzleTypes.get(ExternalLookupPuzzleType.NAME)
                .evaluate(config, submit.answer(), context);
        if (result != PuzzleResult.SOLVED) {
            return new Rejected(RejectionReason.INCORRECT_ANSWER, "Incorrect answer");
        }

        return applyToEngine(sessionId, session, definition, new SubmitAnswer(puzzle.id(), puzzle.solution()));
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

    private Optional<Puzzle> findPuzzle(MissionDefinition definition, String puzzleId, String type) {
        return definition.puzzles().stream()
                .filter(p -> p.id().equals(puzzleId))
                .filter(p -> type.equalsIgnoreCase(p.puzzleType()))
                .findFirst();
    }
}