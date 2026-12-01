package com.team.mission.session;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import com.team.common.error.ForbiddenException;
import com.team.common.error.NotFoundException;
import com.team.mission.catalog.MissionCatalog;
import com.team.team.TeamMember;
import com.team.team.TeamMemberRepository;
import com.team.team.TeamRepository;
import com.team.team.TeamRole;
import com.team.user.CurrentUserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MissionSessionService {

    private final MissionCatalog missionCatalog;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final MissionSessionRepository missionSessionRepository;
    private final CurrentUserService currentUserService;

    public MissionSessionService(MissionCatalog missionCatalog,
                                 TeamRepository teamRepository,
                                 TeamMemberRepository teamMemberRepository,
                                 MissionSessionRepository missionSessionRepository,
                                 CurrentUserService currentUserService) {
        this.missionCatalog = missionCatalog;
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.missionSessionRepository = missionSessionRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public MissionSessionResponse start(String missionId, Long teamId) {
        if (!missionCatalog.exists(missionId)) {
            throw new NotFoundException(ErrorCode.NOT_FOUND, "Mission not found");
        }
        if (!teamRepository.existsById(teamId)) {
            throw new NotFoundException(ErrorCode.TEAM_NOT_FOUND, "Team not found");
        }

        Long userId = currentUserService.getCurrentUserId();

        TeamMember membership = teamMemberRepository.findByTeamIdAndUserId(teamId, userId)
                .orElseThrow(() -> new ForbiddenException(ErrorCode.NOT_A_MEMBER, "User is not a member of this team"));

        if (membership.getRole() != TeamRole.OWNER) {
            throw new ForbiddenException(ErrorCode.FORBIDDEN, "Only the team owner can start a mission");
        }

        if (missionSessionRepository.existsByTeamIdAndMissionIdAndStatus(
                teamId, missionId, MissionSessionStatus.ACTIVE)) {
            throw new ConflictException(ErrorCode.CONFLICT, "The team already has an active session for this mission");
        }

        MissionSession session = new MissionSession();
        session.setTeamId(teamId);
        session.setMissionId(missionId);
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.setStartedBy(userId);

        try {
            return MissionSessionResponse.from(missionSessionRepository.saveAndFlush(session));
        } catch (DataIntegrityViolationException ex) {
            // Δύο αιτήματα την ίδια στιγμή: η βάση (unique index) κρατά μόνο ένα ενεργό.
            throw new ConflictException(ErrorCode.CONFLICT, "The team already has an active session for this mission");
        }
    }
}