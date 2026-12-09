package com.team.journal;

import com.team.mission.api.MissionState;
import com.team.mission.api.SessionStateReader;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Προσωρινή υλοποίηση μέχρι να ανεβάσει το Squad 1 την πραγματική (E2-S3).
 * ΔΙΑΓΡΑΦΕΤΑΙ όταν έρθει η πραγματική, για να μην υπάρχουν δύο beans.
 */
@Component
public class StubSessionStateReader implements SessionStateReader {

    @Override
    public MissionState stateOf(long sessionId) {
        // TODO: βάλε Status.ACTIVE όπως ορίστηκε στο PR του Μέλους 4 (E3-S1)
        return new MissionState(Set.of("ev-101", "ev-102"), Set.of(), Set.of(), null);
    }
}