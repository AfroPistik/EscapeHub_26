package com.team.mission.session;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionDefinitionProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ανάγνωση μιας session για το GET /api/sessions/{id} ("συνέχιση" αποστολής)
 * και της ενεργής session μιας ομάδας για το GET /api/teams/{teamId}/sessions/active.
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
        return toDetails(session);
    }

    @Transactional(readOnly = true)
    public SessionDetailsResponse getActiveDetails(long teamId) {
        MissionSession session = repository
                .findFirstByTeamIdAndStatusOrderByIdDesc(teamId, MissionSessionStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "No active session for this team"));
        return toDetails(session);
    }

    private SessionDetailsResponse toDetails(MissionSession session) {
        Integer progressPercent = definitionProvider.findById(session.getMissionId())
                .map(definition -> MissionProgress.progressPercent(definition, session.toState()))
                .orElse(null);
        return SessionDetailsResponse.of(session, progressPercent);
    }
}