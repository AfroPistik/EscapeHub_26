package com.team.mission.content;

import static org.assertj.core.api.Assertions.assertThat;

import com.team.external.ExternalEntity;
import com.team.external.ExternalQuery;
import com.team.external.ExternalQueryType;
import com.team.external.MockExternalSource;
import com.team.mission.api.Applied;
import com.team.mission.api.ApplyResult;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.engine.StandardMissionEngine;
import com.team.mission.model.Evidence;
import com.team.mission.model.MissionDefinition;
import com.team.mission.model.Puzzle;
import com.team.mission.model.RevealWhen;
import com.team.mission.model.Rule;
import com.team.mission.model.Stage;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** E7-S2 «Διαδρομή Πορτρέτου»: τα δεδομένα από την αποστολή και η λύση από snapshot, χωρίς κλήση στο Wikidata. */
class PortraitPuzzleTest {

    private static final String MISSION = "/missions/villa-diodati.json";
    private static final String PORTRAIT_STAGE_ID = "stage-portrait";
    private static final String SNAPSHOT = "/snapshots/portrait-spouse.json";

    private final ObjectMapper mapper = new ObjectMapper();
    private final StandardMissionEngine engine = new StandardMissionEngine();

    @Test
    void portraitIsVisibleAndNamesTheRelativesFromTheSnapshot() throws IOException {
        Evidence portrait = evidence(definition(), "ev-portrait");
        ExternalEntity person = snapshotPerson();

        assertThat(portrait.initiallyRevealed()).isTrue();
        assertThat(portrait.content())
                .contains(person.values("parent"))
                .contains(person.values("spouse"))
                .doesNotContain(person.label());
    }

    @Test
    void solutionsMatchWhatThePersonLookupReturns() throws IOException {
        MissionDefinition definition = definition();
        ExternalQuery query = new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley");
        MockExternalSource wikidata = new MockExternalSource("wikidata")
                .respondWith(query, List.of(snapshotPerson()));

        ExternalEntity person = wikidata.lookup(query).first().orElseThrow();

        assertThat(puzzle(definition, "portrait-identify").solution()).isEqualTo(person.label());
        assertThat(person.values("spouse"))
                .containsExactly(puzzle(withSpouseFromSnapshot(definition), "portrait-spouse").solution());
    }

    @Test
    void spouseSolutionIsNotStoredInTheMissionData() throws IOException {
        Puzzle spouse = puzzle(definition(), "portrait-spouse");

        assertThat(spouse.solution()).isNull();
        assertThat(spouse.puzzleType()).isEqualTo("external-lookup");
    }

    @Test
    void portraitRouteIsUnlockedFromTheStartAndContainsBothPuzzles() throws IOException {
        MissionDefinition definition = definition();

        assertThat(engine.initialState(definition).unlockedStageIds()).contains(PORTRAIT_STAGE_ID);
        assertThat(definition.stages())
                .filteredOn(stage -> stage.id().equals(PORTRAIT_STAGE_ID))
                .singleElement()
                .satisfies(stage -> assertThat(stage.requiredPuzzleIds())
                        .containsExactlyInAnyOrder("portrait-identify", "portrait-spouse"));
    }

    @Test
    void solvingBothPuzzlesRevealsThePerson() throws IOException {
        MissionDefinition definition = withSpouseFromSnapshot(definition());
        MissionState state = engine.initialState(definition);

        state = solve(definition, state, "portrait-identify", "mary shelley");
        assertThat(state.revealedEvidenceIds()).doesNotContain("person");

        state = solve(definition, state, "portrait-spouse", " Percy Bysshe Shelley ");
        assertThat(state.revealedEvidenceIds()).contains("person");
    }

    @Test
    void parentNamesAreNotAcceptedAsTheSpouse() throws IOException {
        MissionDefinition definition = withSpouseFromSnapshot(definition());
        MissionState state = solve(definition, engine.initialState(definition),
                "portrait-identify", "Mary Shelley");

        for (String parent : snapshotPerson().values("parent")) {
            ApplyResult result = engine.apply(definition, state,
                    new SubmitAnswer("portrait-spouse", parent));

            assertThat(result).isInstanceOfSatisfying(Rejected.class,
                    r -> assertThat(r.code()).isEqualTo(RejectionReason.INCORRECT_ANSWER));
        }
    }

    @Test
    void spouseCannotBeAnsweredBeforeThePersonIsIdentified() throws IOException {
        MissionDefinition definition = withSpouseFromSnapshot(definition());

        ApplyResult result = engine.apply(definition, engine.initialState(definition),
                new SubmitAnswer("portrait-spouse", "Percy Bysshe Shelley"));

        assertThat(result).isInstanceOfSatisfying(Rejected.class,
                r -> assertThat(r.code()).isEqualTo(RejectionReason.PREREQUISITE_NOT_SOLVED));
    }

    @Test
    void puzzlesDoNotDependOnTellingFatherFromMother() throws IOException {
        for (Puzzle puzzle : List.of(puzzle(definition(), "portrait-identify"),
                puzzle(definition(), "portrait-spouse"))) {
            assertThat(puzzle.description().toLowerCase())
                    .doesNotContain("πατέρ", "μητέρ", "father", "mother");
        }
    }

    @Test
    void snapshotRecordsWhenItWasRetrieved() throws IOException {
        JsonNode snapshot = read(SNAPSHOT);

        assertThat(snapshot.path("puzzleId").asString()).isEqualTo("portrait-spouse");
        assertThat(Instant.parse(snapshot.path("retrievedAt").asString()))
                .isBeforeOrEqualTo(Instant.now());
    }

    private MissionState solve(MissionDefinition definition, MissionState state,
                               String puzzleId, String answer) {
        ApplyResult result = engine.apply(definition, state, new SubmitAnswer(puzzleId, answer));
        assertThat(result).isInstanceOf(Applied.class);
        return ((Applied) result).newState();
    }

    /** Η λύση του portrait-spouse έρχεται από το snapshot (ιδιότητα spouse), όχι από τα δεδομένα της αποστολής. */
    private MissionDefinition withSpouseFromSnapshot(MissionDefinition d) throws IOException {
        String spouse = snapshotPerson().values("spouse").get(0);
        Set<Puzzle> puzzles = d.puzzles().stream()
                .map(p -> p.id().equals("portrait-spouse")
                        ? new Puzzle(p.id(), p.description(), spouse, p.puzzleType(), p.prerequisitePuzzleIds())
                        : p)
                .collect(Collectors.toSet());
        return new MissionDefinition(d.id(), d.title(), d.description(), d.evidences(), d.stages(),
                puzzles, d.rules(), d.initialUnlockedStageIds(), d.initialRevealedEvidenceIds());
    }

    /** Διαβάζει την αποστολή. Οι κανόνες φτιάχνονται με το χέρι, γιατί το Rule είναι interface. */
    private MissionDefinition definition() throws IOException {
        JsonNode root = read(MISSION);

        Set<Evidence> evidences = new LinkedHashSet<>();
        for (JsonNode node : root.path("evidences")) {
            evidences.add(mapper.treeToValue(node, Evidence.class));
        }
        Set<Stage> stages = new LinkedHashSet<>();
        for (JsonNode node : root.path("stages")) {
            stages.add(mapper.treeToValue(node, Stage.class));
        }
        Set<Puzzle> puzzles = new LinkedHashSet<>();
        for (JsonNode node : root.path("puzzles")) {
            puzzles.add(mapper.treeToValue(node, Puzzle.class));
        }
        Set<Rule> rules = new LinkedHashSet<>();
        for (JsonNode node : root.path("rules")) {
            if (!"REVEAL_WHEN".equals(node.path("type").asString())) {
                continue; // ο REQUIRES_ALL του τελικού σταδίου δεν αφορά αυτόν τον γρίφο
            }
            rules.add(new RevealWhen(node.path("id").asString(),
                    node.path("targetEvidenceId").asString(),
                    node.path("conditionPuzzleId").asString()));
        }

        return new MissionDefinition(root.path("id").asString(), root.path("title").asString(),
                root.path("description").asString(), evidences, stages, puzzles, rules,
                strings(root.path("initialUnlockedStageIds")),
                strings(root.path("initialRevealedEvidenceIds")));
    }

    private static Set<String> strings(JsonNode array) {
        Set<String> values = new LinkedHashSet<>();
        for (JsonNode value : array) {
            values.add(value.asString());
        }
        return values;
    }

    private ExternalEntity snapshotPerson() throws IOException {
        JsonNode node = read(SNAPSHOT).path("entities").get(0);
        Map<String, List<String>> properties = new LinkedHashMap<>();
        for (String name : List.of("parent", "spouse")) {
            List<String> values = new ArrayList<>();
            for (JsonNode value : node.path("properties").path(name)) {
                values.add(value.asString());
            }
            properties.put(name, values);
        }
        return new ExternalEntity(node.path("id").asString(), node.path("label").asString(),
                node.path("description").asString(), properties);
    }

    private JsonNode read(String resource) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(resource)) {
            assertThat(in).as("resource %s", resource).isNotNull();
            return mapper.readTree(in);
        }
    }

    private static Evidence evidence(MissionDefinition definition, String id) {
        return definition.evidences().stream()
                .filter(e -> e.id().equals(id)).findFirst().orElseThrow();
    }

    private static Puzzle puzzle(MissionDefinition definition, String id) {
        return definition.puzzles().stream()
                .filter(p -> p.id().equals(id)).findFirst().orElseThrow();
    }
}
