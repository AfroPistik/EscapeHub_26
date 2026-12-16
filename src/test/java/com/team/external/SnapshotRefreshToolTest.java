package com.team.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class SnapshotRefreshToolTest {

    private static final ExternalQuery QUERY = new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley");

    private static final String SNAPSHOT = """
            {
              "schemaVersion": 1,
              "puzzleId": "p1",
              "acquisition": {"method": "manual", "url": "https://example.org/old", "note": "old"},
              "source": "wikidata",
              "query": {"type": "PERSON", "term": "Mary Shelley"},
              "retrievedAt": "2026-01-01T00:00:00Z",
              "entities": [
                {"id": "Q1", "label": "Mary Shelley", "description": "writer",
                 "properties": {"spouse": ["Percy Bysshe Shelley"]}}
              ]
            }
            """;

    private final ObjectMapper mapper = JsonMapper.builder().build();
    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private final PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8);

    @TempDir
    Path dir;

    private Path snapshot(String json) throws IOException {
        Path file = dir.resolve("p1.json");
        Files.writeString(file, json, StandardCharsets.UTF_8);
        return file;
    }

    private static ExternalEntity entity(String id, Map<String, List<String>> properties) {
        return new ExternalEntity(id, "Mary Shelley", "writer", properties);
    }

    private static MockExternalSource wikidata(List<ExternalEntity> answer) {
        return new MockExternalSource("wikidata").respondWith(QUERY, answer);
    }

    private int run(MockExternalSource live, boolean write, String... puzzles) throws Exception {
        return SnapshotRefreshTool.refreshAll(dir, Set.of(puzzles), write, Map.of("wikidata", live),
                mapper, out, 0);
    }

    private String output() {
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    @Test
    void dryRunReportsTheDifferenceButDoesNotWrite() throws Exception {
        Path file = snapshot(SNAPSHOT);
        String before = read(file);
        MockExternalSource live = wikidata(List.of(entity("Q1", Map.of(
                "spouse", List.of("Percy Bysshe Shelley"), "parent", List.of("William Godwin")))));

        int failures = run(live, false, "p1");

        assertThat(failures).isZero();
        assertThat(output()).contains("[ΔΙΑΦΟΡΑ]");
        assertThat(read(file)).isEqualTo(before);
    }

    @Test
    void writeUpdatesTheFileAndKeepsTheSolutionProperty() throws Exception {
        Path file = snapshot(SNAPSHOT);
        MockExternalSource live = wikidata(List.of(entity("Q1", Map.of(
                "spouse", List.of("Percy Bysshe Shelley"), "parent", List.of("William Godwin")))));

        int failures = run(live, true, "p1");

        assertThat(failures).isZero();
        ExternalEntity written = mapper.readValue(read(file), ExternalResult.class).first().orElseThrow();
        assertThat(written.values("spouse")).containsExactly("Percy Bysshe Shelley");
        assertThat(written.values("parent")).containsExactly("William Godwin");
        JsonNode root = mapper.readTree(read(file));
        assertThat(root.path("puzzleId").asString()).isEqualTo("p1");
        assertThat(root.path("acquisition").path("method").asString()).isEqualTo("api");
        assertThat(root.path("acquisition").path("url").asString()).isEqualTo("https://www.wikidata.org/wiki/Q1");
    }

    @Test
    void identicalSnapshotIsReportedAndNotRewritten() throws Exception {
        Path file = snapshot(SNAPSHOT);
        String before = read(file);
        MockExternalSource live = wikidata(List.of(entity("Q1", Map.of("spouse", List.of("Percy Bysshe Shelley")))));

        int failures = run(live, true, "p1");

        assertThat(failures).isZero();
        assertThat(output()).contains("[ΙΔΙΟ]");
        assertThat(read(file)).isEqualTo(before);
    }

    @Test
    void losingThePuzzlePropertyBlocksTheWrite() throws Exception {
        Path file = snapshot(SNAPSHOT);
        String before = read(file);
        MockExternalSource live = wikidata(List.of(entity("Q1", Map.of("parent", List.of("William Godwin")))));

        int failures = run(live, true, "p1");

        assertThat(failures).isEqualTo(1);
        assertThat(output()).contains("[ΑΠΟΡΡΙΠΤΕΤΑΙ]").contains("spouse");
        assertThat(read(file)).isEqualTo(before);
    }

    @Test
    void noCommonEntityIsAFailureAndListsTheLiveCandidates() throws Exception {
        Path file = snapshot(SNAPSHOT);
        String before = read(file);
        MockExternalSource live = wikidata(List.of(entity("Q2", Map.of("spouse", List.of("Someone")))));

        int failures = run(live, true, "p1");

        assertThat(failures).isEqualTo(1);
        assertThat(output()).contains("[ΑΠΟΤΥΧΙΑ]").contains("Q2");
        assertThat(read(file)).isEqualTo(before);
    }

    @Test
    void emptyLiveAnswerIsAFailureAndLeavesTheFileUntouched() throws Exception {
        Path file = snapshot(SNAPSHOT);
        String before = read(file);

        int failures = run(wikidata(List.of()), true, "p1");

        assertThat(failures).isEqualTo(1);
        assertThat(read(file)).isEqualTo(before);
    }

    @Test
    void sourceErrorIsAFailure() throws Exception {
        snapshot(SNAPSHOT);
        MockExternalSource live = new MockExternalSource("wikidata")
                .failWith(new ExternalSourceException(ExternalSourceException.Kind.TIMEOUT, "timeout"));

        assertThat(run(live, false, "p1")).isEqualTo(1);
        assertThat(output()).contains("[ΑΠΟΤΥΧΙΑ]");
    }

    @Test
    void unknownSourceIsAFailure() throws Exception {
        snapshot(SNAPSHOT.replace("\"source\": \"wikidata\"", "\"source\": \"nowhere\""));

        assertThat(run(wikidata(List.of()), false, "p1")).isEqualTo(1);
    }

    @Test
    void nonRefreshableSnapshotIsSkippedWithoutCallingTheSource() throws Exception {
        Path file = snapshot(SNAPSHOT.replace("\"schemaVersion\": 1,", "\"schemaVersion\": 1,\n  \"refreshable\": false,"));
        String before = read(file);
        MockExternalSource live = wikidata(List.of(entity("Q1", Map.of("spouse", List.of("X")))));

        int failures = run(live, true, "p1");

        assertThat(failures).isZero();
        assertThat(output()).contains("[ΜΗ ΑΝΑΝΕΩΣΙΜΟ]");
        assertThat(live.calls()).isEmpty();
        assertThat(read(file)).isEqualTo(before);
    }

    @Test
    void unknownPuzzleIdIsRejected() {
        MockExternalSource live = wikidata(List.of());

        assertThatThrownBy(() -> run(live, false, "nope")).isInstanceOf(IllegalArgumentException.class);
    }
}