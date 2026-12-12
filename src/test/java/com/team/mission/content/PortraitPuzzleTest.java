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
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Πορτρέτο: τα δεδομένα του γρίφου και η λύση του με stub, χωρίς κλήση στο Wikidata. */
class PortraitPuzzleTest {

    private static final String PUZZLES = "/puzzles/portrait-puzzles.json";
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
                .containsExactly(puzzle(definition, "portrait-spouse").solution());
    }

    @Test
    void solvingBothPuzzlesRevealsThePerson() throws IOException {
        MissionDefinition definition = definition();
        MissionState state = engine.initialState(definition);

        state = solve(definition, state, "portrait-identify", "mary shelley");
        assertThat(state.revealedEvidenceIds()).doesNotContain("ev-person");

        state = solve(definition, state, "portrait-spouse", " Percy Bysshe Shelley ");
        assertThat(state.revealedEvidenceIds()).contains("ev-person");
    }

    @Test
    void parentNamesAreNotAcceptedAsTheSpouse() throws IOException {
        MissionDefinition definition = definition();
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
        MissionDefinition definition = definition();

        ApplyResult result = engine.apply(definition, engine.initialState(definition),
                new SubmitAnswer("portrait-spouse", "Percy Bysshe Shelley"));

        assertThat(result).isInstanceOfSatisfying(Rejected.class,
                r -> assertThat(r.code()).isEqualTo(RejectionReason.PREREQUISITE_NOT_SOLVED));
    }

    @Test
    void puzzlesDoNotDependOnTellingFatherFromMother() throws IOException {
        for (Puzzle puzzle : definition().puzzles()) {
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

    private MissionDefinition definition() throws IOException {
        JsonNode root = read(PUZZLES);

        Set<Evidence> evidences = new LinkedHashSet<>();
        Set<String> initiallyRevealed = new LinkedHashSet<>();
        for (JsonNode node : root.path("evidences")) {
            Evidence evidence = mapper.treeToValue(node, Evidence.class);
            evidences.add(evidence);
            if (evidence.initiallyRevealed()) {
                initiallyRevealed.add(evidence.id());
            }
        }

        Set<Puzzle> puzzles = new LinkedHashSet<>();
        Set<String> puzzleIds = new LinkedHashSet<>();
        for (JsonNode node : root.path("puzzles")) {
            Puzzle puzzle = mapper.treeToValue(node, Puzzle.class);
            puzzles.add(puzzle);
            puzzleIds.add(puzzle.id());
        }

        Set<Rule> rules = new LinkedHashSet<>();
        for (JsonNode node : root.path("revealRules")) {
            rules.add(mapper.treeToValue(node, RevealWhen.class));
        }

        Stage stage = new Stage("stage-portrait", "Πορτρέτο", Set.of(), puzzleIds);
        return new MissionDefinition(root.path("missionId").asString(), "Villa Diodati", "",
                evidences, Set.of(stage), puzzles, rules, Set.of(stage.id()), initiallyRevealed);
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


