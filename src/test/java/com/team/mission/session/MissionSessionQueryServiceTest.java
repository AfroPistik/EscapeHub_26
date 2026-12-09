package com.team.mission.session;

import com.team.common.error.NotFoundException;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.api.MissionState;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MissionSessionQueryServiceTest {

    private static final String MISSION = "villa-diodati";

    @Mock
    private MissionSessionRepository repository;

    @Mock
    private MissionDefinitionProvider definitionProvider;

    @InjectMocks
    private MissionSessionQueryService service;

    private MissionSession sessionWithProgress() {
        MissionSession session = new MissionSession();
        session.setTeamId(1L);
        session.setMissionId(MISSION);
        session.setStatus(MissionSessionStatus.ACTIVE);
        session.updateProgress(new MissionState(
                Set.of("ev-b", "ev-a"), Set.of("stage-letter"), Set.of("p-letter"), Status.ACTIVE));
        return session;
    }

    @Test
    void getDetails_returnsSavedProgress_sorted() {
        when(repository.findById(5L)).thenReturn(Optional.of(sessionWithProgress()));
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.empty());

        SessionDetailsResponse details = service.getDetails(5L);

        assertEquals(1L, details.teamId());
        assertEquals(MISSION, details.missionId());
        assertEquals(MissionSessionStatus.ACTIVE, details.status());
        assertEquals(List.of("ev-a", "ev-b"), details.revealedEvidenceIds());
        assertEquals(List.of("stage-letter"), details.unlockedStageIds());
        assertEquals(List.of("p-letter"), details.solvedPuzzleIds());
        assertNull(details.completedAt());
        assertNull(details.durationSeconds());
    }

    @Test
    void getDetails_withoutDefinition_hasNoProgressPercent() {
        when(repository.findById(5L)).thenReturn(Optional.of(sessionWithProgress()));
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.empty());

        assertNull(service.getDetails(5L).progressPercent());
    }

    @Test
    void getDetails_withDefinition_calculatesProgressPercent() {
        MissionDefinition definition = new MissionDefinition(MISSION, "Villa Diodati", "test",
                Set.of(), Set.of(),
                Set.of(new Puzzle("p-letter", "d", "s", "text", Set.of()),
                        new Puzzle("p-map", "d", "s", "text", Set.of())),
                Set.of(), Set.of(), Set.of());
        when(repository.findById(5L)).thenReturn(Optional.of(sessionWithProgress()));
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.of(definition));

        assertEquals(50, service.getDetails(5L).progressPercent());
    }

    @Test
    void getDetails_completedSession_showsCompletion() {
        Instant completedAt = Instant.parse("2026-12-09T12:00:00Z");
        MissionSession session = sessionWithProgress();
        session.setStatus(MissionSessionStatus.COMPLETED);
        session.setCompletedAt(completedAt);
        when(repository.findById(5L)).thenReturn(Optional.of(session));
        when(definitionProvider.findById(MISSION)).thenReturn(Optional.empty());

        SessionDetailsResponse details = service.getDetails(5L);

        assertEquals(MissionSessionStatus.COMPLETED, details.status());
        assertEquals(completedAt, details.completedAt());
    }

    @Test
    void getDetails_unknownSession_throwsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getDetails(99L));

        verify(definitionProvider, never()).findById(any());
    }
}