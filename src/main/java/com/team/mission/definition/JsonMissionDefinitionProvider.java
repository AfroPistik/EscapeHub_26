package com.team.mission.definition;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.team.external.ExternalEntity;
import com.team.external.ExternalResult;
import com.team.external.SnapshotStore;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
 * Τα αρχεία διαβάζονται μία φορά στην εκκίνηση. Χαλασμένο αρχείο, αποστολή χωρίς id, διπλό id,
 * άγνωστος τύπος κανόνα ή γρίφος χωρίς σωστή απάντηση σταματούν την εκκίνηση με μήνυμα που λέει
 * ποιο αρχείο φταίει. Νέα αποστολή = νέο αρχείο, χωρίς αλλαγή κώδικα.
 *
 * <p>Γρίφοι external-lookup: η σωστή απάντηση δεν γράφεται στο JSON. Βγαίνει από το snapshot του γρίφου
 * (ADR 004, {@link SnapshotStore}) με το {@code answerTemplate} του, π.χ. "{spouse}" ή
 * "{author} {firstPublishYear}": κάθε {ιδιότητα} γίνεται η πρώτη τιμή της στην πρώτη οντότητα του snapshot.
 */
@Component
public final class JsonMissionDefinitionProvider implements MissionDefinitionProvider {

    static final String DEFAULT_LOCATION = "classpath*:missions/*.json";
    static final String EXTERNAL_LOOKUP = "external-lookup";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([A-Za-z0-9_]+)}");

    private final Map<String, MissionDefinition> definitions;

    @Autowired
    public JsonMissionDefinitionProvider(ObjectMapper objectMapper, SnapshotStore snapshots) {
        this(objectMapper, snapshots, new PathMatchingResourcePatternResolver(), DEFAULT_LOCATION);
    }

    // Για τα tests: διαβάζει από άλλο φάκελο
    JsonMissionDefinitionProvider(ObjectMapper objectMapper, SnapshotStore snapshots,
                                  ResourcePatternResolver resolver, String location) {
        this.definitions = load(objectMapper, snapshots, resolver, location);
    }

    @Override
    public Optional<MissionDefinition> findById(String missionId) {
        if (missionId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(definitions.get(missionId));
    }

    private static Map<String, MissionDefinition> load(ObjectMapper objectMapper, SnapshotStore snapshots,
                                                       ResourcePatternResolver resolver, String location) {
        Map<String, MissionDefinition> result = new TreeMap<>();
        try {
            for (Resource resource : resolver.getResources(location)) {
                MissionDefinition definition = read(objectMapper, snapshots, resource);
                if (result.putIfAbsent(definition.id(), definition) != null) {
                    throw new IllegalStateException("Duplicate mission id: " + definition.id());
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read missions from " + location, e);
        }
        return Collections.unmodifiableMap(result);
    }

    private static MissionDefinition read(ObjectMapper objectMapper, SnapshotStore snapshots, Resource resource)
            throws IOException {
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
        Set<Puzzle> puzzles = file.puzzles() == null
                ? Set.of()
                : file.puzzles().stream()
                .map(puzzle -> toPuzzle(puzzle, snapshots, fileName))
                .collect(Collectors.toUnmodifiableSet());
        Set<Rule> rules = file.rules() == null
                ? Set.of()
                : file.rules().stream()
                .map(rule -> toRule(rule, fileName))
                .collect(Collectors.toUnmodifiableSet());
        return new MissionDefinition(file.id(), file.title(), file.description(),
                copy(file.evidences()), copy(file.stages()), puzzles, rules,
                copy(file.initialUnlockedStageIds()), copy(file.initialRevealedEvidenceIds()));
    }

    // Κανένας γρίφος δεν φτάνει στη μηχανή χωρίς σωστή απάντηση (η μηχανή κάνει solution().trim()).
    private static Puzzle toPuzzle(PuzzleFile puzzle, SnapshotStore snapshots, String fileName) {
        String solution = puzzle.solution();
        if (solution == null && EXTERNAL_LOOKUP.equals(puzzle.puzzleType())) {
            solution = solutionFromSnapshot(puzzle, snapshots, fileName);
        }
        if (solution == null || solution.isBlank()) {
            throw new IllegalStateException("Puzzle '" + puzzle.id() + "' has no solution in " + fileName);
        }
        return new Puzzle(puzzle.id(), puzzle.description(), solution, puzzle.puzzleType(),
                copy(puzzle.prerequisitePuzzleIds()), puzzle.answerTemplate());
    }

    private static String solutionFromSnapshot(PuzzleFile puzzle, SnapshotStore snapshots, String fileName) {
        String where = "puzzle '" + puzzle.id() + "' in " + fileName;
        if (puzzle.answerTemplate() == null || puzzle.answerTemplate().isBlank()) {
            throw new IllegalStateException("No answerTemplate for external-lookup " + where);
        }
        ExternalEntity entity = snapshots.forPuzzle(puzzle.id())
                .flatMap(ExternalResult::first)
                .orElseThrow(() -> new IllegalStateException("No snapshot for " + where));
        Matcher placeholder = PLACEHOLDER.matcher(puzzle.answerTemplate());
        StringBuilder answer = new StringBuilder();
        while (placeholder.find()) {
            String property = placeholder.group(1);
            List<String> values = entity.values(property);
            if (values.isEmpty()) {
                throw new IllegalStateException("Snapshot has no property '" + property + "' for " + where);
            }
            placeholder.appendReplacement(answer, Matcher.quoteReplacement(values.get(0)));
        }
        placeholder.appendTail(answer);
        return answer.toString();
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
                       List<Evidence> evidences, List<Stage> stages, List<PuzzleFile> puzzles, List<RuleFile> rules,
                       List<String> initialUnlockedStageIds, List<String> initialRevealedEvidenceIds) { }

    // Ένας γρίφος όπως είναι στο JSON· το answerTemplate χρειάζεται μόνο για τους external-lookup.
    @JsonIgnoreProperties(ignoreUnknown = true)
    record PuzzleFile(String id, String description, String solution, String answerTemplate,
                      String puzzleType, List<String> prerequisitePuzzleIds) { }

    // Ένας κανόνας όπως είναι στο JSON· κάθε τύπος χρησιμοποιεί μόνο τα δικά του πεδία.
    @JsonIgnoreProperties(ignoreUnknown = true)
    record RuleFile(String type, String id, String targetEvidenceId, String conditionPuzzleId,
                    String targetStageId, Set<String> requiredEvidenceIds) { }
}