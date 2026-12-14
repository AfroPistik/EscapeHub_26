package com.team.external;

import java.io.IOException;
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
 * Άδεια απάντηση της πηγής δεν αντικαθιστά ποτέ υπάρχον snapshot.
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

        int failures = 0;
        for (Path file : snapshotFiles(dir, wanted)) {
            if (!refresh(file, sources, mapper, write)) {
                failures++;
            }
            Thread.sleep(PAUSE_MS); // ευγένεια προς τα δημόσια APIs
        }
        System.out.println(write ? "Τέλος." : "Τέλος (dry-run: πρόσθεσε --write για να γραφτούν τα αρχεία).");
        if (failures > 0) {
            throw new IllegalStateException(failures + " snapshot(s) δεν ελέγχθηκαν (δες τα [ΑΠΟΤΥΧΙΑ] παραπάνω)");
        }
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

    /** @return false μόνο αν δεν μπόρεσε να ελεγχθεί (σφάλμα API ή άγνωστη πηγή). */
    private static boolean refresh(Path file, Map<String, ExternalSource> sources,
                                   ObjectMapper mapper, boolean write) throws IOException {
        String id = idOf(file);
        String json = Files.readString(file, StandardCharsets.UTF_8);
        ExternalResult current = mapper.readValue(json, ExternalResult.class);

        ExternalSource source = sources.get(current.source());
        if (source == null) {
            System.out.println("[ΑΠΟΤΥΧΙΑ] " + id + ": άγνωστη πηγή '" + current.source() + "'");
            return false;
        }
        ExternalResult live;
        try {
            live = source.lookup(current.query());
        } catch (ExternalSourceException e) {
            System.out.println("[ΑΠΟΤΥΧΙΑ] " + id + ": " + e.kind() + " - " + e.getMessage());
            return false;
        }
        Set<String> knownIds = new LinkedHashSet<>();
        for (ExternalEntity entity : current.entities()) {
            knownIds.add(entity.id());
        }
        List<ExternalEntity> matched = new ArrayList<>();
        for (ExternalEntity entity : live.entities()) {
            if (knownIds.contains(entity.id())) {
                matched.add(entity);
            }
        }
        if (matched.isEmpty()) {
            System.out.println("[ΠΑΡΑΛΕΙΠΕΤΑΙ] " + id + ": καμία οντότητα του snapshot δεν βρέθηκε στη live απάντηση, "
                    + "το snapshot μένει όπως είναι");
            return true;
        }
        live = new ExternalResult(live.source(), live.query(), matched, live.retrievedAt());
        if (SnapshotFirstResolver.sameContent(current, live)) {
            System.out.println("[ΙΔΙΟ] " + id);
            return true;
        }
        System.out.println("[ΔΙΑΦΟΡΑ] " + id + ":");
        System.out.println("    snapshot: " + describe(current));
        System.out.println("    live:     " + describe(live));
        if (write) {
            String oldUrl = mapper.readTree(json).path("acquisition").path("url").asString();
            Files.writeString(file, render(mapper, id, oldUrl, live), StandardCharsets.UTF_8);
            System.out.println("           γράφτηκε: " + file);
        }
        return true;
    }

    private static List<String> describe(ExternalResult result) {
        return result.entities().stream()
                .map(e -> e.id() + " " + e.label() + " " + e.properties())
                .toList();
    }

    private static String render(ObjectMapper mapper, String puzzleId, String oldUrl, ExternalResult live) {
        Map<String, Object> acquisition = new LinkedHashMap<>();
        acquisition.put("method", "api");
        acquisition.put("url", oldUrl);
        acquisition.put("note", "Ανανεώθηκε αυτόματα από το SnapshotRefreshTool (ADR 004). Έλεγξε το diff πριν το commit.");

        Map<String, Object> query = new LinkedHashMap<>();
        query.put("type", live.query().type().name());
        query.put("term", live.query().term());

        List<Map<String, Object>> entities = new ArrayList<>();
        for (ExternalEntity entity : live.entities()) {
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
        doc.put("source", live.source());
        doc.put("query", query);
        doc.put("retrievedAt", live.retrievedAt().toString());
        doc.put("entities", entities);
        return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(doc) + System.lineSeparator();
    }
}