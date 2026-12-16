package com.team.mission.session;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MissionSessionRepository extends JpaRepository<MissionSession, Long> {

    boolean existsByTeamIdAndMissionIdAndStatus(Long teamId, String missionId, MissionSessionStatus status);

    Optional<MissionSession> findByTeamIdAndMissionIdAndStatus(Long teamId, String missionId, MissionSessionStatus status);

    Optional<MissionSession> findFirstByTeamIdAndStatusOrderByIdDesc(Long teamId, MissionSessionStatus status);
}