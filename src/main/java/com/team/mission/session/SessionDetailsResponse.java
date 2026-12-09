package com.team.mission.session;

import com.team.mission.api.MissionState;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Η πλήρης εικόνα μιας session για το GET /api/sessions/{id}:
 * στοιχεία, χρόνος και αποθηκευμένη πρόοδος, ώστε η ομάδα να συνεχίσει από εκεί που έμεινε.
 * Το progressPercent είναι null όταν δεν υπάρχει ακόμα ορισμός της αποστολής.
 */
public record SessionDetailsResponse(
        Long id,
        Long teamId,
        String missionId,
        MissionSessionStatus status,
        Instant startedAt,
        Instant completedAt,
        Long durationSeconds,
        Integer progressPercent,
        List<String> revealedEvidenceIds,
        List<String> unlockedStageIds,
        List<String> solvedPuzzleIds
) {

    public static SessionDetailsResponse of(MissionSession session, Integer progressPercent) {
        MissionState state = session.toState();
        return new SessionDetailsResponse(
                session.getId(),
                session.getTeamId(),
                session.getMissionId(),
                session.getStatus(),
                session.getStartedAt(),
                session.getCompletedAt(),
                MissionProgress.durationSeconds(session.getStartedAt(), session.getCompletedAt()),
                progressPercent,
                sorted(state.revealedEvidenceIds()),
                sorted(state.unlockedStageIds()),
                sorted(state.solvedPuzzleIds())
        );
    }

    private static List<String> sorted(Set<String> ids) {
        return List.copyOf(new TreeSet<>(ids));
    }
}