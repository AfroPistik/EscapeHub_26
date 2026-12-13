package com.team.mission.session;

import com.team.common.error.ConflictException;
import com.team.common.error.ForbiddenException;
import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.MissionEngine;
import com.team.mission.api.MissionState;
import com.team.mission.catalog.MissionCatalog;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Status;
import com.team.team.TeamMember;
import com.team.team.TeamMemberRepository;
import com.team.team.TeamRepository;
import com.team.team.TeamRole;
import com.team.user.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MissionSessionServiceTest {

    private static final String MISSION = "villa-diodati";
    private static final Long TEAM_ID = 1L;
    private static final Long USER_ID = 7L;

    @Mock
    private MissionCatalog missionCatalog;

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @Mock
    private MissionSessionRepository missionSessionRepository;

    @Mock
    private CurrentUserService currentUserService;

    @Mock
    private MissionDefinitionProvider definitionProvider;

    @Mock
    private MissionEngine engine;

    private MissionSessionService service;

    @BeforeEach
    void setUp() {
        service = new MissionSessionService(
                missionCatalog,
                teamRepository,
                teamMemberRepository,
                missionSessionRepository,
                currentUserService,
                definitionProvider,
                engine
        );
    }

    private TeamMember membershipWithRole(TeamRole role) {
        TeamMember member = mock(TeamMember.class);
        when(member.getRole()).thenReturn(role);
        return member;
    }

    // Ρυθμίζει ό,τι χρειάζεται μέχρι και τον έλεγχο του ρόλου, για τον χρήστη με id 7.
    private void givenMissionAndTeamExistAndUserHasRole(TeamRole role) {
        TeamMember membership = membershipWithRole(role);
        when(missionCatalog.exists(MISSION)).thenReturn(true);
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        when(currentUserService.getCurrentUserId()).thenReturn(USER_ID);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID))
                .thenReturn(Optional.of(membership));
    }

    @Test
    void start_asOwner_savesActiveSessionAndReturnsIt() {
        givenMissionAndTeamExistAndUserHasRole(TeamRole.OWNER);
        when(missionSessionRepository.findByTeamIdAndMissionIdAndStatus(
                TEAM_ID, MISSION, MissionSessionStatus.ACTIVE)).thenReturn(Optional.empty());
        when(missionSessionRepository.saveAndFlush(any(MissionSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MissionSessionService.StartResult result = service.start(MISSION, TEAM_ID);
        MissionSessionResponse response = result.session();

        ArgumentCaptor<MissionSession> captor = ArgumentCaptor.forClass(MissionSession.class);
        verify(missionSessionRepository).saveAndFlush(captor.capture());
        assertEquals(TEAM_ID, captor.getValue().getTeamId());
        assertEquals(MISSION, captor.getValue().getMissionId());
        assertEquals(MissionSessionStatus.ACTIVE, captor.getValue().getStatus());
        assertEquals(USER_ID, captor.getValue().getStartedBy());
        assertTrue(result.created());
        assertEquals(MISSION, response.missionId());
        assertEquals(MissionSessionStatus.ACTIVE, response.status());
    }

    @Test
    void start_whenMissionDoesNotExist_throwsNotFound() {
        when(missionCatalog.exists(MISSION)).thenReturn(false);

        assertThrows(NotFoundException.class, () -> service.start(MISSION, TEAM_ID));

        verifyNoInteractions(teamRepository);
        verify(missionSessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void start_whenTeamDoesNotExist_throwsNotFound() {
        when(missionCatalog.exists(MISSION)).thenReturn(true);
        when(teamRepository.existsById(TEAM_ID)).thenReturn(false);

        assertThrows(NotFoundException.class, () -> service.start(MISSION, TEAM_ID));

        verify(missionSessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void start_whenUserIsNotMember_throwsForbidden() {
        when(missionCatalog.exists(MISSION)).thenReturn(true);
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        when(currentUserService.getCurrentUserId()).thenReturn(USER_ID);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class, () -> service.start(MISSION, TEAM_ID));

        verify(missionSessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void start_whenUserIsOnlyMember_throwsForbidden() {
        givenMissionAndTeamExistAndUserHasRole(TeamRole.MEMBER);

        assertThrows(ForbiddenException.class, () -> service.start(MISSION, TEAM_ID));

        verify(missionSessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void start_whenActiveSessionAlreadyExists_returnsExistingSessionWithoutCreatingNew() {
        givenMissionAndTeamExistAndUserHasRole(TeamRole.OWNER);
        MissionSession existing = new MissionSession();
        existing.setTeamId(TEAM_ID);
        existing.setMissionId(MISSION);
        existing.setStatus(MissionSessionStatus.ACTIVE);
        when(missionSessionRepository.findByTeamIdAndMissionIdAndStatus(
                TEAM_ID, MISSION, MissionSessionStatus.ACTIVE)).thenReturn(Optional.of(existing));

        MissionSessionService.StartResult result = service.start(MISSION, TEAM_ID);

        assertFalse(result.created());
        assertEquals(MISSION, result.session().missionId());
        assertEquals(MissionSessionStatus.ACTIVE, result.session().status());
        verify(missionSessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void start_whenDatabaseRejectsSecondActiveSession_throwsConflict() {
        givenMissionAndTeamExistAndUserHasRole(TeamRole.OWNER);
        when(missionSessionRepository.findByTeamIdAndMissionIdAndStatus(
                TEAM_ID, MISSION, MissionSessionStatus.ACTIVE)).thenReturn(Optional.empty());
        when(missionSessionRepository.saveAndFlush(any(MissionSession.class)))
                .thenThrow(new DataIntegrityViolationException("uq_mission_sessions_one_active"));

        assertThrows(ConflictException.class, () -> service.start(MISSION, TEAM_ID));
    }

    @Test
    void start_whenMissionDefinitionExists_savesItsInitialState() {
        givenMissionAndTeamExistAndUserHasRole(TeamRole.OWNER);
        MissionDefinition definition = new MissionDefinition(MISSION, "Villa Diodati", "test",
                Set.of(), Set.of(), Set.of(), Set.of(), Set.of("stage-letter"), Set.of());
        MissionState initial = new MissionState(Set.of(), Set.of("stage-letter"), Set.of(), Status.ACTIVE);
        when(missionSessionRepository.findByTeamIdAndMissionIdAndStatus(
                TEAM_ID, MISSION, MissionSessionStatus.ACTIVE)).thenReturn(Optional.empty());
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.of(definition));
        when(engine.initialState(definition)).thenReturn(initial);
        when(missionSessionRepository.saveAndFlush(any(MissionSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.start(MISSION, TEAM_ID);

        ArgumentCaptor<MissionSession> captor = ArgumentCaptor.forClass(MissionSession.class);
        verify(missionSessionRepository).saveAndFlush(captor.capture());
        assertEquals(initial, captor.getValue().toState());
    }
}