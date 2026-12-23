package com.team.mission.session;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.puzzle.CollaborativeContributionStore;
import com.team.puzzle.CollaborativePuzzleType;
import com.team.puzzle.CollaborativeStatus;
import com.team.user.CurrentUserService;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Η κατάσταση ενός γρίφου συνεργασίας για τον τρέχοντα χρήστη (E6-S4), π.χ. «περιμένει συνεργάτη».
 * Ο έλεγχος ότι ο χρήστης είναι μέλος της ομάδας γίνεται στον controller.
 */
@Service
public class CollaborativeStatusService {

    private final MissionSessionRepository repository;
    private final MissionDefinitionProvider definitionProvider;
    private final CollaborativeContributionStore store;
    private final CurrentUserService currentUserService;

    public CollaborativeStatusService(MissionSessionRepository repository,
                                      MissionDefinitionProvider definitionProvider,
                                      CollaborativeContributionStore store,
                                      CurrentUserService currentUserService) {
        this.repository = repository;
        this.definitionProvider = definitionProvider;
        this.store = store;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public CollaborativeStatus statusOf(long sessionId, String puzzleId) {
        MissionSession session = repository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Session not found"));
        MissionDefinition definition = definitionProvider.findById(session.getMissionId())
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Mission definition not found"));
        Puzzle puzzle = definition.puzzles().stream()
                .filter(p -> p.id().equals(puzzleId))
                .filter(p -> CollaborativePuzzleType.NAME.equalsIgnoreCase(p.puzzleType()))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND,
                        "Collaborative puzzle not found: " + puzzleId));

        Map<String, Object> config = Map.of(CollaborativePuzzleType.SOLUTION_KEY, puzzle.solution());
        List<String> partIds = CollaborativePuzzleType.partIdsOf(config);
        boolean solved = session.toState().solvedPuzzleIds().contains(puzzleId);
        return CollaborativeStatus.of(puzzleId, partIds, store.contributions(sessionId, puzzleId),
                currentUserService.getCurrentUserId(), solved);
    }
}


