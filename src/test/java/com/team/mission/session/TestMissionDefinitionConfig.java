package com.team.mission.session;

import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RequiresAll;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Rule;
import com.team.mission.model.Stage;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.Optional;
import java.util.Set;

/**
 * Μικρός ορισμός αποστολής ΜΟΝΟ για tests, με δικό του id (test-mission).
 * Φορτώνεται ρητά με @Import από όσα tests τον χρειάζονται. Είναι @Primary γιατί ο
 * EmptyMissionDefinitionProvider (@Component) υπάρχει πάντα στο context.
 *
 * stage-start (ανοιχτό): γρίφος p-open, απάντηση "1816" → αποκαλύπτει ev-a.
 * stage-final (κλειδωμένο): γρίφος p-final, απάντηση "frankenstein".
 * Το stage-final ξεκλειδώνει όταν έχουν αποκαλυφθεί ev-a και ev-b (το ev-b με inspect).
 */
@TestConfiguration
public class TestMissionDefinitionConfig {

    public static final String TEST_MISSION = "test-mission";

    public static MissionDefinition definition() {
        return new MissionDefinition(
                TEST_MISSION,
                "Test mission",
                "Μικρή αποστολή μόνο για tests",
                Set.of(new Evidence("ev-a", "Evidence A", false, "local", null, "a"),
                        new Evidence("ev-b", "Evidence B", false, "local", null, "b")),
                Set.of(new Stage("stage-start", "Start", Set.of("stage-final"), Set.of("p-open")),
                        new Stage("stage-final", "Final", Set.of(), Set.of("p-final"))),
                Set.of(new Puzzle("p-open", "Open puzzle", "1816", "text", Set.of()),
                        new Puzzle("p-final", "Final puzzle", "frankenstein", "text", Set.of())),
                Set.<Rule>of(new RevealWhen("reveal-a", "ev-a", "p-open"),
                        new RequiresAll("unlock-final", "stage-final", Set.of("ev-a", "ev-b"))),
                Set.of("stage-start"),
                Set.of());
    }

    @Bean
    @Primary
    MissionDefinitionProvider testMissionDefinitionProvider() {
        MissionDefinition definition = definition();
        return missionId -> TEST_MISSION.equals(missionId) ? Optional.of(definition) : Optional.empty();
    }
}