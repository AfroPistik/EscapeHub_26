package com.team.mission.session;

import java.time.Instant;

public record MissionSessionResponse(
        Long id,
        Long teamId,
        String missionId,
        MissionSessionStatus status,
        Instant startedAt
) {

    public static MissionSessionResponse from(MissionSession session) {
        return new MissionSessionResponse(
                session.getId(),
                session.getTeamId(),
                session.getMissionId(),
                session.getStatus(),
                session.getStartedAt()
        );
    }
}