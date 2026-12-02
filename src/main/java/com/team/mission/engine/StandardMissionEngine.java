package com.team.mission.engine;

import com.team.mission.api.Action;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.MissionEngine;
import com.team.mission.api.MissionState;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Status;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class StandardMissionEngine implements MissionEngine {

    @Override
    public MissionState initialState(MissionDefinition definition) {
        return new MissionState(
                Set.copyOf(definition.initialRevealedEvidenceIds()),
                Set.copyOf(definition.initialUnlockedStageIds()),
                Set.of(),
                Status.ACTIVE
        );
    }

    @Override
    public ApplyResult apply(MissionState state, Action action) {
        throw new UnsupportedOperationException("Θα υλοποιηθεί στο E3-S2");
    }

    @Override
    public boolean canPerform(MissionState state, Action action) {
        return state.status() == Status.ACTIVE;
    }
}