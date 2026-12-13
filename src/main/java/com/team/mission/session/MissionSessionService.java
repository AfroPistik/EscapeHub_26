package com.team.mission.session;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import com.team.common.error.ForbiddenException;
import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.MissionEngine;
import com.team.mission.catalog.MissionCatalog;
import com.team.team.TeamMember;
import com.team.team.TeamMemberRepository;
import com.team.team.TeamRepository;
import com.team.team.TeamRole;
import com.team.user.CurrentUserService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class MissionSessionService {

    /** Η session και αν δημιουργήθηκε τώρα (true) ή υπήρχε ήδη ενεργή (false). */
    public record StartResult(MissionSessionResponse session, boolean created) {
    }

    private final MissionCatalog missionCatalog;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final MissionSessionRepository missionSessionRepository;
    private final CurrentUserService currentUserService;
    private final MissionDefinitionProvider definitionProvider;
    private final MissionEngine engine;

    public MissionSessionService(MissionCatalog missionCatalog,
                                 TeamRepository teamRepository,
                                 TeamMemberRepository teamMemberRepository,
                                 MissionSessionRepository missionSessionRepository,
                                 CurrentUserService currentUserService,
                                 MissionDefinitionProvider definitionProvider,
                                 MissionEngine engine) {
        this.missionCatalog = missionCatalog;
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.missionSessionRepository = missionSessionRepository;
        this.currentUserService = currentUserService;
        this.definitionProvider = definitionProvider;
        this.engine = engine;
    }

    @Transactional
    public StartResult start(String missionId, Long teamId) {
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

        Optional<MissionSession> active = missionSessionRepository.findByTeamIdAndMissionIdAndStatus(
                teamId, missionId, MissionSessionStatus.ACTIVE);
        if (active.isPresent()) {
            return new StartResult(MissionSessionResponse.from(active.get()), false);
        }

        MissionSession session = new MissionSession();
        session.setTeamId(teamId);
        session.setMissionId(missionId);
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.setStartedBy(userId);
        // Αρχική πρόοδος από τον ορισμό της αποστολής (αν υπάρχει ήδη ορισμός).
        definitionProvider.findById(missionId)
                .map(engine::initialState)
                .ifPresent(session::updateProgress);

        try {
            return new StartResult(MissionSessionResponse.from(missionSessionRepository.saveAndFlush(session)), true);
        } catch (DataIntegrityViolationException ex) {
            // Δύο αιτήματα την ίδια στιγμή: η βάση (unique index) κρατά μόνο ένα ενεργό.
            throw new ConflictException(ErrorCode.CONFLICT, "The team already has an active session for this mission");
        }
    }
}