package com.team.mission.session;

import com.team.common.error.ConflictException;
import com.team.common.error.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MissionSessionCompletionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-07T18:00:00Z");
    private static final Long SESSION_ID = 5L;

    @Mock
    private MissionSessionRepository missionSessionRepository;

    private MissionSessionCompletionService service;

    @BeforeEach
    void setUp() {
        service = new MissionSessionCompletionService(
                missionSessionRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private MissionSession sessionWithStatus(MissionSessionStatus status) {
        MissionSession session = new MissionSession();
        session.setTeamId(1L);
        session.setMissionId("villa-diodati");
        session.setStatus(status);
        return session;
    }

    @Test
    void complete_activeSession_setsCompletedAndWritesCompletedAt() {
        MissionSession session = sessionWithStatus(MissionSessionStatus.ACTIVE);
        when(missionSessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session));

        MissionSession result = service.complete(SESSION_ID);

        assertEquals(MissionSessionStatus.COMPLETED, result.getStatus());
        assertEquals(NOW, result.getCompletedAt());
        verify(missionSessionRepository).save(session);
    }

    @Test
    void complete_alreadyCompletedSession_keepsOriginalCompletedAt() {
        Instant earlier = Instant.parse("2026-12-07T17:00:00Z");
        MissionSession session = sessionWithStatus(MissionSessionStatus.COMPLETED);
        session.setCompletedAt(earlier);
        when(missionSessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session));

        MissionSession result = service.complete(SESSION_ID);

        assertEquals(earlier, result.getCompletedAt());
        verify(missionSessionRepository, never()).save(any());
    }

    @Test
    void complete_unknownSession_throwsNotFound() {
        when(missionSessionRepository.findById(SESSION_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.complete(SESSION_ID));
    }

    @Test
    void requireActive_activeSession_returnsIt() {
        MissionSession session = sessionWithStatus(MissionSessionStatus.ACTIVE);
        when(missionSessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session));

        assertSame(session, service.requireActive(SESSION_ID));
        assertNull(session.getCompletedAt());
    }

    @Test
    void requireActive_completedSession_throwsConflict() {
        MissionSession session = sessionWithStatus(MissionSessionStatus.COMPLETED);
        when(missionSessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session));

        assertThrows(ConflictException.class, () -> service.requireActive(SESSION_ID));
    }

    @Test
    void requireActive_unknownSession_throwsNotFound() {
        when(missionSessionRepository.findById(SESSION_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.requireActive(SESSION_ID));
    }
}