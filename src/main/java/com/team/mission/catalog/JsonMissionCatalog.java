package com.team.mission.catalog;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Κατάλογος αποστολών από αρχεία JSON: ένα αρχείο ανά αποστολή στον φάκελο missions/.
 * Νέα αποστολή = νέο αρχείο, χωρίς αλλαγή κώδικα.
 */
@Component
public final class JsonMissionCatalog implements MissionCatalog {

    static final String DEFAULT_LOCATION = "classpath*:missions/*.json";

    private final Map<String, MissionSummary> missions;

    @Autowired
    public JsonMissionCatalog(ObjectMapper objectMapper) {
        this(objectMapper, new PathMatchingResourcePatternResolver(), DEFAULT_LOCATION);
    }

    // Για τα tests: διαβάζει από άλλο φάκελο
    JsonMissionCatalog(ObjectMapper objectMapper, ResourcePatternResolver resolver, String location) {
        this.missions = load(objectMapper, resolver, location);
    }

    @Override
    public List<MissionSummary> findAll() {
        return List.copyOf(missions.values());
    }

    @Override
    public Optional<MissionSummary> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(missions.get(id));
    }

    private static Map<String, MissionSummary> load(ObjectMapper objectMapper,
                                                    ResourcePatternResolver resolver,
                                                    String location) {
        Map<String, MissionSummary> result = new TreeMap<>();
        try {
            for (Resource resource : resolver.getResources(location)) {
                MissionFile file;
                try (InputStream in = resource.getInputStream()) {
                    file = objectMapper.readValue(in, MissionFile.class);
                }
                if (file.id() == null || file.id().isBlank()) {
                    throw new IllegalStateException("Mission without id: " + resource.getFilename());
                }
                MissionSummary summary = new MissionSummary(
                        file.id(),
                        file.title(),
                        file.description(),
                        file.difficulty(),
                        file.estimatedMinutes());
                if (result.putIfAbsent(file.id(), summary) != null) {
                    throw new IllegalStateException("Duplicate mission id: " + file.id());
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read missions from " + location, e);
        }
        return Collections.unmodifiableMap(result);
    }

    // Η μορφή του αρχείου. Αγνοεί ό,τι άλλο προσθέσει το Squad 2 (διαδρομές, γρίφους, απαντήσεις).
    @JsonIgnoreProperties(ignoreUnknown = true)
    record MissionFile(String id,
                       String title,
                       String description,
                       MissionDifficulty difficulty,
                       Integer estimatedMinutes) { }
}