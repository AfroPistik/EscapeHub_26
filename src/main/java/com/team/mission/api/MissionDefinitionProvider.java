package com.team.mission.api;

import com.team.mission.model.MissionDefinition;

import java.util.Optional;

/**
 * Πηγή του πλήρους ορισμού μιας αποστολής (στάδια, στοιχεία, γρίφοι, κανόνες).
 * Τη χρησιμοποιεί το Squad 1 (session) και την υλοποιεί το Squad 2 (E7).
 */
public interface MissionDefinitionProvider {

    Optional<MissionDefinition> findById(String missionId);
}