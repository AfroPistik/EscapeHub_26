package com.team.mission.session;

import com.team.common.error.ForbiddenException;
import com.team.common.error.NotFoundException;
import com.team.team.TeamMemberRepository;
import com.team.user.CurrentUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SessionAccessServiceTest {

    private static final Long SESSION_ID = 5L;
    private static final Long TEAM_ID = 10L;
    private static final Long USER_ID = 7L;

    @Mock
    private MissionSessionRepository missionSessionRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @Mock
    private CurrentUserService currentUserService;

    @InjectMocks
    private SessionAccessService service;

    private MissionSession sessionOfTeam() {
        MissionSession session = new MissionSession();
        session.setTeamId(TEAM_ID);
        return session;
    }

    @Test
    void requireMemberAccess_returnsSession_whenUserIsMemberOfTheTeam() {
        MissionSession session = sessionOfTeam();
        when(missionSessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session));
        when(currentUserService.getCurrentUserId()).thenReturn(USER_ID);
        when(teamMemberRepository.existsByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(true);

        MissionSession result = service.requireMemberAccess(SESSION_ID);

        assertSame(session, result);
    }

    @Test
    void requireMemberAccess_throwsNotFound_whenSessionDoesNotExist() {
        when(missionSessionRepository.findById(SESSION_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.requireMemberAccess(SESSION_ID));

        verifyNoInteractions(teamMemberRepository);
        verifyNoInteractions(currentUserService);
    }

    @Test
    void requireMemberAccess_throwsForbidden_whenUserIsNotMemberOfTheTeam() {
        when(missionSessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(sessionOfTeam()));
        when(currentUserService.getCurrentUserId()).thenReturn(USER_ID);
        when(teamMemberRepository.existsByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(false);

        assertThrows(ForbiddenException.class, () -> service.requireMemberAccess(SESSION_ID));
    }
}