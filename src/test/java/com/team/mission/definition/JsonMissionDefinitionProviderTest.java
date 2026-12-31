package com.team.mission.definition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.team.external.ClasspathSnapshotStore;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RequiresAll;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Rule;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class JsonMissionDefinitionProviderTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    private JsonMissionDefinitionProvider providerFrom(String location) {
        return new JsonMissionDefinitionProvider(objectMapper, new ClasspathSnapshotStore(objectMapper),
                new PathMatchingResourcePatternResolver(), location);
    }

    private JsonMissionDefinitionProvider testFolder(String folder) {
        return providerFrom("classpath*:mission-definitions-test/" + folder + "/*.json");
    }

    private static Puzzle puzzle(MissionDefinition definition, String puzzleId) {
        return definition.puzzles().stream()
                .filter(p -> p.id().equals(puzzleId))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void readsAllPartsOfTheMission() {
        MissionDefinition gamma = testFolder("valid").findById("gamma").orElseThrow();

        assertEquals("Gamma", gamma.title());
        assertEquals(2, gamma.evidences().size());
        assertEquals(2, gamma.stages().size());
        assertEquals(1, gamma.puzzles().size());
        assertEquals("42", gamma.puzzles().iterator().next().solution());
        assertEquals(Set.of("stage-a"), gamma.initialUnlockedStageIds());
        assertEquals(Set.of("ev-a"), gamma.initialRevealedEvidenceIds());
    }

    @Test
    void readsBothRuleTypes() {
        Set<Rule> rules = testFolder("valid").findById("gamma").orElseThrow().rules();

        assertEquals(Set.of(
                new RevealWhen("r-reveal-b", "ev-b", "p-a"),
                new RequiresAll("r-final", "stage-final", Set.of("ev-a", "ev-b"))), rules);
    }

    @Test
    void unknownOrNullIdReturnsEmpty() {
        JsonMissionDefinitionProvider provider = testFolder("valid");

        assertTrue(provider.findById("no-such-mission").isEmpty());
        assertTrue(provider.findById(null).isEmpty());
    }

    @Test
    void missingListsBecomeEmptySets() {
        MissionDefinition beta = providerFrom("classpath*:missions-test/valid/*.json").findById("beta").orElseThrow();

        assertTrue(beta.evidences().isEmpty());
        assertTrue(beta.stages().isEmpty());
        assertTrue(beta.puzzles().isEmpty());
        assertTrue(beta.rules().isEmpty());
        assertTrue(beta.initialUnlockedStageIds().isEmpty());
        assertTrue(beta.initialRevealedEvidenceIds().isEmpty());
    }

    @Test
    void unknownRuleTypeStopsLoadingAndNamesTheFile() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> testFolder("unknown-rule"));

        assertTrue(e.getMessage().contains("SOMETHING_ELSE"), e.getMessage());
        assertTrue(e.getMessage().contains("bad-rule.json"), e.getMessage());
    }

    @Test
    void malformedJsonStopsLoadingAndNamesTheFile() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> testFolder("malformed"));

        assertTrue(e.getMessage().contains("broken.json"), e.getMessage());
    }

    @Test
    void missionWithoutIdStopsLoading() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> providerFrom("classpath*:missions-test/no-id/*.json"));

        assertTrue(e.getMessage().contains("bad.json"), e.getMessage());
    }

    @Test
    void duplicateIdStopsLoading() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> providerFrom("classpath*:missions-test/duplicate/*.json"));

        assertTrue(e.getMessage().contains("same"), e.getMessage());
    }

    @Test
    void loadsTheRealVillaDiodatiMission() {
        MissionDefinition villa = providerFrom(JsonMissionDefinitionProvider.DEFAULT_LOCATION)
                .findById("villa-diodati").orElseThrow();

        assertEquals(4, villa.stages().size());
        assertEquals(6, villa.puzzles().size());
        assertEquals(4, villa.rules().size());
        assertEquals(Set.of("stage-letter", "stage-book", "stage-portrait"), villa.initialUnlockedStageIds());
        assertTrue(villa.rules().contains(
                new RequiresAll("r-final-archive", "final-archive", Set.of("geneva-1816", "person", "book"))));
    }

    @Test
    void externalLookupSolutionsComeFromTheSnapshots() {
        MissionDefinition villa = providerFrom(JsonMissionDefinitionProvider.DEFAULT_LOCATION)
                .findById("villa-diodati").orElseThrow();

        assertEquals("Cologny 1816", puzzle(villa, "villa-diodati-lookup-1816").solution());
        assertEquals("Mary Shelley 1818", puzzle(villa, "book-prometheus").solution());
        assertEquals("Percy Bysshe Shelley", puzzle(villa, "portrait-spouse").solution());
        assertTrue(villa.puzzles().stream().allMatch(p -> p.solution() != null && !p.solution().isBlank()));
    }

    @Test
    void externalLookupPuzzlesKeepTheirAnswerTemplate() {
        MissionDefinition villa = providerFrom(JsonMissionDefinitionProvider.DEFAULT_LOCATION)
                .findById("villa-diodati").orElseThrow();

        // Το answerTemplate περνά από το JSON στο Puzzle. Χωρίς αυτό, ο MissionProgressService δεν θα
        // αναγνώριζε τους γρίφους external-lookup και θα τους έστελνε σιωπηλά στη μηχανή.
        assertEquals("{meetingPlace} {meetingYear}", puzzle(villa, "villa-diodati-lookup-1816").answerTemplate());
        assertEquals("{author} {firstPublishYear}", puzzle(villa, "book-prometheus").answerTemplate());
        assertEquals("{spouse}", puzzle(villa, "portrait-spouse").answerTemplate());
        assertEquals(3, villa.puzzles().stream()
                .filter(p -> JsonMissionDefinitionProvider.EXTERNAL_LOOKUP.equals(p.puzzleType()))
                .count());
        assertTrue(villa.puzzles().stream()
                .filter(p -> JsonMissionDefinitionProvider.EXTERNAL_LOOKUP.equals(p.puzzleType()))
                .allMatch(p -> p.answerTemplate() != null && !p.answerTemplate().isBlank()));
    }

    @Test
    void externalLookupWithoutTemplateStopsLoading() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> testFolder("lookup-no-template"));

        assertTrue(e.getMessage().contains("answerTemplate"), e.getMessage());
        assertTrue(e.getMessage().contains("no-template.json"), e.getMessage());
    }

    @Test
    void externalLookupWithoutSnapshotStopsLoading() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> testFolder("lookup-no-snapshot"));

        assertTrue(e.getMessage().contains("No snapshot"), e.getMessage());
        assertTrue(e.getMessage().contains("no-such-snapshot"), e.getMessage());
    }

    @Test
    void unknownSnapshotPropertyStopsLoading() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> testFolder("lookup-bad-property"));

        assertTrue(e.getMessage().contains("nickname"), e.getMessage());
        assertTrue(e.getMessage().contains("bad-property.json"), e.getMessage());
    }
}