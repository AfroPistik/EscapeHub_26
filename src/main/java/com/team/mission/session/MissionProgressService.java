package com.team.mission.session;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.mission.api.Action;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.MissionEngine;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Status;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Εφαρμόζει μια ενέργεια παίκτη σε μια session: φορτώνει την κατάσταση από τη βάση,
 * καλεί τη μηχανή αποστολής και αποθηκεύει τη νέα κατάσταση μόνο αν η ενέργεια έγινε δεκτή.
 * Όταν η νέα κατάσταση είναι COMPLETED, η session ολοκληρώνεται (status και completedAt).
 */
@Service
public class MissionProgressService {

    private final MissionSessionRepository repository;
    private final MissionDefinitionProvider definitionProvider;
    private final MissionEngine engine;
    private final MissionSessionCompletionService completionService;

    public MissionProgressService(MissionSessionRepository repository,
                                  MissionDefinitionProvider definitionProvider,
                                  MissionEngine engine,
                                  MissionSessionCompletionService completionService) {
        this.repository = repository;
        this.definitionProvider = definitionProvider;
        this.engine = engine;
        this.completionService = completionService;
    }

    @Transactional
    public ApplyResult applyAction(long sessionId, Action action) {
        // 404 αν δεν υπάρχει, 409 αν έχει ήδη ολοκληρωθεί.
        MissionSession session = completionService.requireActive(sessionId);
        MissionDefinition definition = definitionProvider.findById(session.getMissionId())
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Mission definition not found"));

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
}