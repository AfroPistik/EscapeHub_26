package com.team.mission.session;

import com.team.common.error.ErrorCode;
import com.team.common.error.ForbiddenException;
import com.team.common.error.NotFoundException;
import com.team.team.TeamMemberRepository;
import com.team.user.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Έλεγχος πρόσβασης σε session αποστολής: μόνο τα μέλη της ομάδας της session.
 * Το χρησιμοποιούν όλα τα endpoints που δουλεύουν πάνω σε session.
 */
@Service
public class SessionAccessService {

    private final MissionSessionRepository missionSessionRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final CurrentUserService currentUserService;

    public SessionAccessService(MissionSessionRepository missionSessionRepository,
                                TeamMemberRepository teamMemberRepository,
                                CurrentUserService currentUserService) {
        this.missionSessionRepository = missionSessionRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.currentUserService = currentUserService;
    }

    /**
     * Επιστρέφει τη session αν ο συνδεδεμένος χρήστης είναι μέλος της ομάδας της.
     * Ανύπαρκτη session: 404. Μη μέλος: 403 (NOT_A_MEMBER).
     */
    @Transactional(readOnly = true)
    public MissionSession requireMemberAccess(Long sessionId) {
        MissionSession session = missionSessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Session not found"));

        requireTeamMember(session.getTeamId());

        return session;
    }

    /**
     * Περνά μόνο αν ο συνδεδεμένος χρήστης είναι μέλος της ομάδας, αλλιώς 403 (NOT_A_MEMBER).
     */
    @Transactional(readOnly = true)
    public void requireTeamMember(Long teamId) {
        Long userId = currentUserService.getCurrentUserId();

        if (!teamMemberRepository.existsByTeamIdAndUserId(teamId, userId)) {
            throw new ForbiddenException(ErrorCode.NOT_A_MEMBER, "User is not a member of this team");
        }
    }
}