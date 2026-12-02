package com.team.mission.session;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MissionSessionRepository extends JpaRepository<MissionSession, Long> {

    boolean existsByTeamIdAndMissionIdAndStatus(Long teamId, String missionId, MissionSessionStatus status);
}