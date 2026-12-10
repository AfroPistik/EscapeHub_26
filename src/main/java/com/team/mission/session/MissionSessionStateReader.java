package com.team.mission.session;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionState;
import com.team.mission.api.SessionSnapshot;
import com.team.mission.api.SessionStateReader;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class MissionSessionStateReader implements SessionStateReader {

    private final MissionSessionRepository repository;

    public MissionSessionStateReader(MissionSessionRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    @Override
    public SessionSnapshot snapshotOf(long sessionId) {
        MissionSession session = repository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Session not found"));
        return new SessionSnapshot(
                session.getId(), session.getTeamId(), session.getMissionId(), session.toState());
    }

    @Override
    public MissionState stateOf(long sessionId) {
        return null;
    }
}