package com.team.mission.catalog;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class JsonMissionCatalogTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    private JsonMissionCatalog catalogFrom(String folder) {
        return new JsonMissionCatalog(objectMapper, new PathMatchingResourcePatternResolver(),
                "classpath*:missions-test/" + folder + "/*.json");
    }

    @Test
    void readsAllMissionsSortedById() {
        assertEquals(List.of(
                        new MissionSummary("alpha", "Alpha", "Πρώτη αποστολή", MissionDifficulty.EASY, 30),
                        new MissionSummary("beta", "Beta", "Δεύτερη αποστολή", MissionDifficulty.HARD, 90)),
                catalogFrom("valid").findAll());
    }

    @Test
    void readsDifficultyAndEstimatedMinutes() {
        MissionSummary beta = catalogFrom("valid").findById("beta").orElseThrow();
        assertEquals(MissionDifficulty.HARD, beta.difficulty());
        assertEquals(90, beta.estimatedMinutes());
    }

    @Test
    void ignoresUnknownFieldsSoAnswersNeverReachTheSummary() {
        MissionSummary alpha = catalogFrom("valid").findById("alpha").orElseThrow();
        assertEquals("Alpha", alpha.title());
        assertFalse(alpha.toString().contains("secret"));
    }

    @Test
    void findByIdAndExistsForUnknownOrNullId() {
        JsonMissionCatalog catalog = catalogFrom("valid");
        assertTrue(catalog.findById("nope").isEmpty());
        assertTrue(catalog.findById(null).isEmpty());
        assertTrue(catalog.exists("beta"));
        assertFalse(catalog.exists("nope"));
    }

    @Test
    void missingFolderGivesEmptyList() {
        assertTrue(catalogFrom("does-not-exist").findAll().isEmpty());
    }

    @Test
    void duplicateIdsStopTheApplication() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> catalogFrom("duplicate"));
        assertTrue(e.getMessage().contains("same"));
    }

    @Test
    void missionWithoutIdStopsTheApplication() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> catalogFrom("no-id"));
        assertTrue(e.getMessage().contains("bad.json"));
    }

    @Test
    void realMissionsFolderContainsVillaDiodati() {
        assertTrue(new JsonMissionCatalog(objectMapper).exists("villa-diodati"));
    }

    @Test
    void villaDiodatiHasDifficultyAndEstimatedMinutes() {
        MissionSummary villa = new JsonMissionCatalog(objectMapper).findById("villa-diodati").orElseThrow();
        assertNotNull(villa.difficulty());
        assertNotNull(villa.estimatedMinutes());
    }
}