package com.team.team;

import com.team.common.error.ConflictException;
import com.team.common.error.ForbiddenException;
import com.team.common.error.NotFoundException;
import com.team.user.CurrentUserService;
import com.team.user.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MembershipServiceRemoveTest {

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @Mock
    private CurrentUserService currentUserService;

    @InjectMocks
    private MembershipService membershipService;

    @Test
    void removeMember_deletesTarget_whenCurrentUserIsOwner() {
        Long teamId = 10L;
        User owner = mock(User.class);
        when(owner.getId()).thenReturn(1L);

        TeamMember ownerMembership = mock(TeamMember.class);
        when(ownerMembership.getRole()).thenReturn(TeamRole.OWNER);
        TeamMember targetMembership = mock(TeamMember.class);

        when(teamRepository.existsById(teamId)).thenReturn(true);
        when(currentUserService.getCurrentUser()).thenReturn(owner);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, 1L)).thenReturn(Optional.of(ownerMembership));
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, 2L)).thenReturn(Optional.of(targetMembership));

        membershipService.removeMember(teamId, 2L);

        verify(teamMemberRepository).delete(targetMembership);
    }

    @Test
    void removeMember_throwsNotFound_whenTeamDoesNotExist() {
        when(teamRepository.existsById(99L)).thenReturn(false);

        assertThrows(NotFoundException.class, () -> membershipService.removeMember(99L, 2L));

        verify(teamMemberRepository, never()).delete(any(TeamMember.class));
    }

    @Test
    void removeMember_throwsForbidden_whenCurrentUserIsNotMember() {
        Long teamId = 10L;
        User outsider = mock(User.class);
        when(outsider.getId()).thenReturn(5L);

        when(teamRepository.existsById(teamId)).thenReturn(true);
        when(currentUserService.getCurrentUser()).thenReturn(outsider);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, 5L)).thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class, () -> membershipService.removeMember(teamId, 2L));

        verify(teamMemberRepository, never()).delete(any(TeamMember.class));
    }

    @Test
    void removeMember_throwsForbidden_whenCurrentUserIsOnlyMember() {
        Long teamId = 10L;
        User member = mock(User.class);
        when(member.getId()).thenReturn(2L);

        TeamMember memberMembership = mock(TeamMember.class);
        when(memberMembership.getRole()).thenReturn(TeamRole.MEMBER);

        when(teamRepository.existsById(teamId)).thenReturn(true);
        when(currentUserService.getCurrentUser()).thenReturn(member);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, 2L)).thenReturn(Optional.of(memberMembership));

        assertThrows(ForbiddenException.class, () -> membershipService.removeMember(teamId, 1L));

        verify(teamMemberRepository, never()).delete(any(TeamMember.class));
    }

    @Test
    void removeMember_throwsConflict_whenOwnerRemovesThemselves() {
        Long teamId = 10L;
        User owner = mock(User.class);
        when(owner.getId()).thenReturn(1L);

        TeamMember ownerMembership = mock(TeamMember.class);
        when(ownerMembership.getRole()).thenReturn(TeamRole.OWNER);

        when(teamRepository.existsById(teamId)).thenReturn(true);
        when(currentUserService.getCurrentUser()).thenReturn(owner);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, 1L)).thenReturn(Optional.of(ownerMembership));

        assertThrows(ConflictException.class, () -> membershipService.removeMember(teamId, 1L));

        verify(teamMemberRepository, never()).delete(any(TeamMember.class));
    }

    @Test
    void removeMember_throwsNotFound_whenTargetIsNotMember() {
        Long teamId = 10L;
        User owner = mock(User.class);
        when(owner.getId()).thenReturn(1L);

        TeamMember ownerMembership = mock(TeamMember.class);
        when(ownerMembership.getRole()).thenReturn(TeamRole.OWNER);

        when(teamRepository.existsById(teamId)).thenReturn(true);
        when(currentUserService.getCurrentUser()).thenReturn(owner);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, 1L)).thenReturn(Optional.of(ownerMembership));
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, 3L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> membershipService.removeMember(teamId, 3L));

        verify(teamMemberRepository, never()).delete(any(TeamMember.class));
    }
}