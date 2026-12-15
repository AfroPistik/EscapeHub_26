package com.team.external;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Εργαλείο ανανέωσης των snapshots (E5-S6, ADR 004). Για κάθε snapshot ξανακάνει το ίδιο ερώτημα
 * στην πηγή και συγκρίνει. Χωρίς --write είναι dry-run (δεν αλλάζει αρχείο).
 *
 * <pre>
 * Παράμετροι:
 *   --puzzle=id1,id2   μόνο αυτά (προεπιλογή: όλα)
 *   --write            γράψε τα αρχεία (προεπιλογή: μόνο αναφορά)
 *   --dir=path         φάκελος snapshots (προεπιλογή: src/main/resources/snapshots)
 * </pre>
 * Κανόνες ασφαλείας:
 * <ul>
 *   <li>Ανανεώνονται μόνο οντότητες που ήδη υπάρχουν στο snapshot (ίδιο id).</li>
 *   <li>Αν δεν βρεθεί καμία γνωστή οντότητα, είναι αποτυχία και το αρχείο δεν αλλάζει.</li>
 *   <li>Αν η live απάντηση δεν έχει οντότητα ή ιδιότητα του snapshot, δεν γράφεται τίποτα.</li>
 *   <li>Snapshots με {@code "refreshable": false} (χειροκίνητες λίστες) παραλείπονται.</li>
 * </ul>
 */
public final class SnapshotRefreshTool {

    private static final Path DEFAULT_DIR = Path.of("src", "main", "resources", "snapshots");
    private static final String EXTENSION = ".json";
    private static final long PAUSE_MS = 1000;

    private SnapshotRefreshTool() {
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        Path dir = DEFAULT_DIR;
        Set<String> wanted = new LinkedHashSet<>();
        boolean write = false;
        for (String arg : args) {
            if (arg.startsWith("--dir=")) {
                dir = Path.of(arg.substring("--dir=".length()));
            } else if (arg.startsWith("--puzzle=")) {
                for (String id : arg.substring("--puzzle=".length()).split(",")) {
                    if (!id.isBlank()) {
                        wanted.add(id.strip());
                    }
                }
            } else if ("--write".equals(arg)) {
                write = true;
            } else {
                throw new IllegalArgumentException("Άγνωστη παράμετρος: " + arg
                        + " (επιτρέπονται: --puzzle=, --write, --dir=)");
            }
        }

        ObjectMapper mapper = JsonMapper.builder().build();
        Map<String, ExternalSource> sources = new LinkedHashMap<>();
        sources.put(WikidataExternalSource.SOURCE_NAME, new WikidataExternalSource(mapper));
        sources.put(OpenLibraryExternalSource.SOURCE_NAME, new OpenLibraryExternalSource(mapper));

        int failures = refreshAll(dir, wanted, write, sources, mapper, System.out, PAUSE_MS);
        System.out.println(write ? "Τέλος." : "Τέλος (dry-run: πρόσθεσε --write για να γραφτούν τα αρχεία).");
        if (failures > 0) {
            throw new IllegalStateException(failures
                    + " snapshot(s) δεν ανανεώθηκαν (δες τα [ΑΠΟΤΥΧΙΑ] και [ΑΠΟΡΡΙΠΤΕΤΑΙ] παραπάνω)");
        }
    }

    /** Ο πυρήνας του εργαλείου, χωριστά από το main ώστε να δοκιμάζεται. Επιστρέφει πόσα απέτυχαν. */
    static int refreshAll(Path dir, Set<String> wanted, boolean write, Map<String, ExternalSource> sources,
                          ObjectMapper mapper, PrintStream out, long pauseMs)
            throws IOException, InterruptedException {
        int failures = 0;
        for (Path file : snapshotFiles(dir, wanted)) {
            if (!refresh(file, sources, mapper, write, out)) {
                failures++;
            }
            if (pauseMs > 0) {
                Thread.sleep(pauseMs); // ευγένεια προς τα δημόσια APIs
            }
        }
        return failures;
    }

    private static List<Path> snapshotFiles(Path dir, Set<String> wanted) throws IOException {
        if (!Files.isDirectory(dir)) {
            throw new IllegalArgumentException("Δεν βρέθηκε ο φάκελος " + dir.toAbsolutePath()
                    + " (τρέξε από τη ρίζα του project ή δώσε --dir=)");
        }
        List<Path> files = new ArrayList<>();
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(p -> p.toString().endsWith(EXTENSION)).sorted().forEach(files::add);
        }
        if (!wanted.isEmpty()) {
            files.removeIf(p -> !wanted.contains(idOf(p)));
            if (files.size() != wanted.size()) {
                throw new IllegalArgumentException("Δεν βρέθηκαν όλα τα snapshots: " + wanted);
            }
        }
        return files;
    }

    private static String idOf(Path file) {
        Path fileName = file.getFileName();
        if (fileName == null) {
            throw new IllegalArgumentException("Δεν είναι αρχείο snapshot: " + file);
        }
        String name = fileName.toString();
        return name.substring(0, name.length() - EXTENSION.length());
    }

    /** @return false αν το snapshot δεν μπόρεσε να ελεγχθεί ή η ανανέωση απορρίφθηκε. */
    private static boolean refresh(Path file, Map<String, ExternalSource> sources, ObjectMapper mapper,
                                   boolean write, PrintStream out) throws IOException {
        String id = idOf(file);
        String json = Files.readString(file, StandardCharsets.UTF_8);
        JsonNode root = mapper.readTree(json);
        if (!root.path("refreshable").asBoolean(true)) {
            out.println("[ΜΗ ΑΝΑΝΕΩΣΙΜΟ] " + id + ": χειροκίνητη λίστα, δεν ανανεώνεται με το εργαλείο");
            return true;
        }
        ExternalResult current = mapper.readValue(json, ExternalResult.class);

        ExternalSource source = sources.get(current.source());
        if (source == null) {
            out.println("[ΑΠΟΤΥΧΙΑ] " + id + ": άγνωστη πηγή '" + current.source() + "'");
            return false;
        }
        ExternalResult live;
        try {
            live = source.lookup(current.query());
        } catch (ExternalSourceException e) {
            out.println("[ΑΠΟΤΥΧΙΑ] " + id + ": " + e.kind() + " - " + e.getMessage());
            return false;
        }

        List<ExternalEntity> known = SnapshotComparison.knownEntities(current, live);
        if (known.isEmpty()) {
            out.println("[ΑΠΟΤΥΧΙΑ] " + id + ": καμία οντότητα του snapshot δεν βρέθηκε στη live απάντηση");
            out.println("    snapshot: " + describe(current.entities()));
            out.println("    live:     " + describe(live.entities()));
            return false;
        }
        List<String> lost = SnapshotComparison.lostData(current, known);
        if (!lost.isEmpty()) {
            out.println("[ΑΠΟΡΡΙΠΤΕΤΑΙ] " + id + ": η live απάντηση θα έσβηνε δεδομένα, δεν γράφεται τίποτα:");
            lost.forEach(item -> out.println("    - " + item));
            return false;
        }
        if (SnapshotComparison.sameContent(current.entities(), known)) {
            out.println("[ΙΔΙΟ] " + id);
            return true;
        }

        out.println("[ΔΙΑΦΟΡΑ] " + id + ":");
        out.println("    snapshot: " + describe(current.entities()));
        out.println("    live:     " + describe(known));
        if (write) {
            ExternalResult refreshed = new ExternalResult(live.source(), live.query(), known, live.retrievedAt());
            String oldUrl = root.path("acquisition").path("url").asString();
            Files.writeString(file, render(mapper, id, provenanceUrl(live.source(), known.get(0), oldUrl), refreshed),
                    StandardCharsets.UTF_8);
            out.println("           γράφτηκε: " + file);
        }
        return true;
    }

    private static List<String> describe(List<ExternalEntity> entities) {
        return entities.stream()
                .map(e -> e.id() + " " + e.label() + " " + e.properties())
                .toList();
    }

    /** Η σελίδα της οντότητας στην πηγή· αν δεν την ξέρουμε, μένει το προηγούμενο url. */
    private static String provenanceUrl(String source, ExternalEntity first, String oldUrl) {
        String entityId = first.id();
        if (WikidataExternalSource.SOURCE_NAME.equals(source) && entityId.matches("Q\\d+")) {
            return "https://www.wikidata.org/wiki/" + entityId;
        }
        if (OpenLibraryExternalSource.SOURCE_NAME.equals(source) && entityId.matches("OL\\d+W")) {
            return "https://openlibrary.org/works/" + entityId;
        }
        return oldUrl;
    }

    private static String render(ObjectMapper mapper, String puzzleId, String url, ExternalResult refreshed) {
        Map<String, Object> acquisition = new LinkedHashMap<>();
        acquisition.put("method", "api");
        acquisition.put("url", url);
        acquisition.put("note", "Ανανεώθηκε με ζωντανή κλήση στο εργαλείο SnapshotRefreshTool (ADR 004).");

        Map<String, Object> query = new LinkedHashMap<>();
        query.put("type", refreshed.query().type().name());
        query.put("term", refreshed.query().term());

        List<Map<String, Object>> entities = new ArrayList<>();
        for (ExternalEntity entity : refreshed.entities()) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("id", entity.id());
            e.put("label", entity.label());
            e.put("description", entity.description());
            e.put("properties", entity.properties());
            entities.add(e);
        }

        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("schemaVersion", 1);
        doc.put("puzzleId", puzzleId);
        doc.put("acquisition", acquisition);
        doc.put("source", refreshed.source());
        doc.put("query", query);
        doc.put("retrievedAt", refreshed.retrievedAt().toString());
        doc.put("entities", entities);
        return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(doc) + System.lineSeparator();
    }
}