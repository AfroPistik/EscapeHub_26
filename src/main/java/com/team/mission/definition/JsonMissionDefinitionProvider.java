package com.team.mission.definition;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.team.mission.api.MissionDefinitionProvider;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RequiresAll;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Rule;
import com.team.mission.model.Stage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Πλήρεις ορισμοί αποστολών για τη μηχανή, από αρχεία JSON: ένα αρχείο ανά αποστολή στον φάκελο missions/.
 * Τα αρχεία διαβάζονται μία φορά στην εκκίνηση. Χαλασμένο αρχείο, αποστολή χωρίς id, διπλό id
 * ή άγνωστος τύπος κανόνα σταματούν την εκκίνηση με μήνυμα που λέει ποιο αρχείο φταίει.
 * Νέα αποστολή = νέο αρχείο, χωρίς αλλαγή κώδικα.
 */
@Component
public final class JsonMissionDefinitionProvider implements MissionDefinitionProvider {

    static final String DEFAULT_LOCATION = "classpath*:missions/*.json";

    private final Map<String, MissionDefinition> definitions;

    @Autowired
    public JsonMissionDefinitionProvider(ObjectMapper objectMapper) {
        this(objectMapper, new PathMatchingResourcePatternResolver(), DEFAULT_LOCATION);
    }

    // Για τα tests: διαβάζει από άλλο φάκελο
    JsonMissionDefinitionProvider(ObjectMapper objectMapper, ResourcePatternResolver resolver, String location) {
        this.definitions = load(objectMapper, resolver, location);
    }

    @Override
    public Optional<MissionDefinition> findById(String missionId) {
        if (missionId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(definitions.get(missionId));
    }

    private static Map<String, MissionDefinition> load(ObjectMapper objectMapper,
                                                       ResourcePatternResolver resolver,
                                                       String location) {
        Map<String, MissionDefinition> result = new TreeMap<>();
        try {
            for (Resource resource : resolver.getResources(location)) {
                MissionDefinition definition = read(objectMapper, resource);
                if (result.putIfAbsent(definition.id(), definition) != null) {
                    throw new IllegalStateException("Duplicate mission id: " + definition.id());
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read missions from " + location, e);
        }
        return Collections.unmodifiableMap(result);
    }

    private static MissionDefinition read(ObjectMapper objectMapper, Resource resource) throws IOException {
        String fileName = resource.getFilename();
        MissionFile file;
        try (InputStream in = resource.getInputStream()) {
            file = objectMapper.readValue(in, MissionFile.class);
        } catch (JacksonException e) {
            throw new IllegalStateException("Invalid mission file: " + fileName, e);
        }
        if (file.id() == null || file.id().isBlank()) {
            throw new IllegalStateException("Mission without id: " + fileName);
        }
        Set<Rule> rules = file.rules() == null
                ? Set.of()
                : file.rules().stream()
                .map(rule -> toRule(rule, fileName))
                .collect(Collectors.toUnmodifiableSet());
        return new MissionDefinition(file.id(), file.title(), file.description(),
                copy(file.evidences()), copy(file.stages()), copy(file.puzzles()), rules,
                copy(file.initialUnlockedStageIds()), copy(file.initialRevealedEvidenceIds()));
    }

    // Το Rule είναι interface: ο τύπος του κανόνα αποφασίζεται από το πεδίο "type" του JSON.
    private static Rule toRule(RuleFile rule, String fileName) {
        if (rule.type() == null) {
            throw new IllegalStateException("Rule without type in " + fileName);
        }
        return switch (rule.type()) {
            case "REVEAL_WHEN" -> new RevealWhen(rule.id(), rule.targetEvidenceId(), rule.conditionPuzzleId());
            case "REQUIRES_ALL" -> new RequiresAll(rule.id(), rule.targetStageId(), rule.requiredEvidenceIds());
            default -> throw new IllegalStateException("Unknown rule type '" + rule.type() + "' in " + fileName);
        };
    }

    private static <T> Set<T> copy(Collection<T> values) {
        return values == null ? Set.of() : Set.copyOf(values);
    }

    // Η μορφή του αρχείου. Αγνοεί πεδία που αφορούν μόνο τον κατάλογο (difficulty, estimatedMinutes).
    @JsonIgnoreProperties(ignoreUnknown = true)
    record MissionFile(String id, String title, String description,
                       List<Evidence> evidences, List<Stage> stages, List<Puzzle> puzzles, List<RuleFile> rules,
                       List<String> initialUnlockedStageIds, List<String> initialRevealedEvidenceIds) { }

    // Ένας κανόνας όπως είναι στο JSON· κάθε τύπος χρησιμοποιεί μόνο τα δικά του πεδία.
    @JsonIgnoreProperties(ignoreUnknown = true)
    record RuleFile(String type, String id, String targetEvidenceId, String conditionPuzzleId,
                    String targetStageId, Set<String> requiredEvidenceIds) { }
}