package com.team.mission.session;

import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.model.MissionDefinition;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Προσωρινή υλοποίηση μέχρι το E7 (Squad 2): δεν γνωρίζει καμία αποστολή.
 * Όταν μπει η πραγματική υλοποίηση, αυτή η κλάση σβήνεται.
 */
@Component
public class EmptyMissionDefinitionProvider implements MissionDefinitionProvider {

    @Override
    public Optional<MissionDefinition> findById(String missionId) {
        return Optional.empty();
    }
}