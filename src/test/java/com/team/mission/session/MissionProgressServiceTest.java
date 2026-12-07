package com.team.mission.session;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.MissionEngine;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MissionProgressServiceTest {

    private static final String MISSION = "villa-diodati";
    private static final SubmitAnswer ACTION = new SubmitAnswer("p-letter", "1816");
    private static final MissionDefinition DEFINITION = new MissionDefinition(
            MISSION, "Villa Diodati", "test",
            Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of());

    @Mock
    private MissionSessionRepository repository;

    @Mock
    private MissionDefinitionProvider definitionProvider;

    @Mock
    private MissionEngine engine;

    @Mock
    private MissionSessionCompletionService completionService;

    @InjectMocks
    private MissionProgressService service;

    private MissionSession activeSession() {
        MissionSession session = new MissionSession();
        session.setTeamId(1L);
        session.setMissionId(MISSION);
        session.setStatus(MissionSessionStatus.ACTIVE);
        return session;
    }

    @Test
    void applied_savesTheNewState_withoutCompleting() {
        MissionSession session = activeSession();
        MissionState newState = new MissionState(
                Set.of("ev-letter"), Set.of("stage-letter"), Set.of("p-letter"), Status.ACTIVE);
        when(completionService.requireActive(1L)).thenReturn(session);
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.of(DEFINITION));
        when(engine.apply(DEFINITION, session.toState(), ACTION)).thenReturn(new Applied(newState));

        ApplyResult result = service.applyAction(1L, ACTION);

        assertEquals(new Applied(newState), result);
        assertEquals(newState, session.toState());
        verify(repository).save(session);
        verify(completionService, never()).complete(any());
    }

    @Test
    void appliedWithCompletedState_completesTheSession() {
        MissionSession session = activeSession();
        MissionState finalState = new MissionState(
                Set.of("ev-letter"), Set.of("stage-final"), Set.of("p-letter"), Status.COMPLETED);
        when(completionService.requireActive(1L)).thenReturn(session);
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.of(DEFINITION));
        when(engine.apply(DEFINITION, session.toState(), ACTION)).thenReturn(new Applied(finalState));

        service.applyAction(1L, ACTION);

        verify(repository).save(session);
        verify(completionService).complete(1L);
    }

    @Test
    void rejected_changesNothing() {
        MissionSession session = activeSession();
        MissionState before = session.toState();
        Rejected rejected = new Rejected(RejectionReason.INCORRECT_ANSWER, "Wrong answer");
        when(completionService.requireActive(1L)).thenReturn(session);
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.of(DEFINITION));
        when(engine.apply(DEFINITION, before, ACTION)).thenReturn(rejected);

        ApplyResult result = service.applyAction(1L, ACTION);

        assertSame(rejected, result);
        assertEquals(before, session.toState());
        verify(repository, never()).save(any());
        verify(completionService, never()).complete(any());
    }

    @Test
    void completedSession_isRejectedBeforeTheEngine() {
        when(completionService.requireActive(1L))
                .thenThrow(new ConflictException(ErrorCode.CONFLICT, "The session is already completed"));

        assertThrows(ConflictException.class, () -> service.applyAction(1L, ACTION));
        verify(engine, never()).apply(any(), any(), any());
        verify(repository, never()).save(any());
    }

    @Test
    void unknownSession_throwsNotFound() {
        when(completionService.requireActive(99L))
                .thenThrow(new NotFoundException(ErrorCode.NOT_FOUND, "Session not found"));

        assertThrows(NotFoundException.class, () -> service.applyAction(99L, ACTION));
        verify(repository, never()).save(any());
    }

    @Test
    void unknownMissionDefinition_throwsNotFound() {
        when(completionService.requireActive(1L)).thenReturn(activeSession());
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.applyAction(1L, ACTION));
        verify(repository, never()).save(any());
    }
}