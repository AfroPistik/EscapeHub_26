package com.team.mission.session;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionDefinitionProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ανάγνωση μιας session για το GET /api/sessions/{id} ("συνέχιση" αποστολής).
 * Ο έλεγχος ότι ο χρήστης είναι μέλος της ομάδας γίνεται στον controller.
 */
@Service
public class MissionSessionQueryService {

    private final MissionSessionRepository repository;
    private final MissionDefinitionProvider definitionProvider;

    public MissionSessionQueryService(MissionSessionRepository repository,
                                      MissionDefinitionProvider definitionProvider) {
        this.repository = repository;
        this.definitionProvider = definitionProvider;
    }

    @Transactional(readOnly = true)
    public SessionDetailsResponse getDetails(long sessionId) {
        MissionSession session = repository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Session not found"));
        Integer progressPercent = definitionProvider.findById(session.getMissionId())
                .map(definition -> MissionProgress.progressPercent(definition, session.toState()))
                .orElse(null);
        return SessionDetailsResponse.of(session, progressPercent);
    }
}
