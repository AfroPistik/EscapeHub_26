package com.team.mission.session;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class MissionSessionCompletionService {

    private final MissionSessionRepository missionSessionRepository;
    private final Clock clock;

    public MissionSessionCompletionService(MissionSessionRepository missionSessionRepository, Clock clock) {
        this.missionSessionRepository = missionSessionRepository;
        this.clock = clock;
    }

    /**
     * Βάζει τη session σε COMPLETED και γράφει το completedAt. Καλείται όταν η μηχανή
     * (Squad 2) δηλώσει ότι η κατάσταση έγινε COMPLETED. Αν είναι ήδη ολοκληρωμένη,
     * δεν αλλάζει τίποτα (το πρώτο completedAt μένει).
     */
    @Transactional
    public MissionSession complete(Long sessionId) {
        MissionSession session = find(sessionId);
        if (session.getStatus() == MissionSessionStatus.COMPLETED) {
            return session;
        }
        session.setStatus(MissionSessionStatus.COMPLETED);
        session.setCompletedAt(Instant.now(clock));
        missionSessionRepository.save(session);
        return session;
    }

    /**
     * Για τις ενέργειες παίκτη: αν η session έχει ολοκληρωθεί, δεν γίνονται δεκτές ενέργειες (409).
     */
    @Transactional(readOnly = true)
    public MissionSession requireActive(Long sessionId) {
        MissionSession session = find(sessionId);
        if (session.getStatus() != MissionSessionStatus.ACTIVE) {
            throw new ConflictException(ErrorCode.CONFLICT, "The session is already completed");
        }
        return session;
    }

    private MissionSession find(Long sessionId) {
        return missionSessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException(ErrorCode.NOT_FOUND, "Session not found"));
    }
}