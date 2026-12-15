package com.team.external;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Διαβάζει τα snapshots από τον φάκελο {@code snapshots/<puzzleId>.json} του classpath.
 * Τα snapshots είναι αμετάβλητα όσο τρέχει η εφαρμογή, άρα κρατιούνται σε μνήμη.
 */
@Component
public final class ClasspathSnapshotStore implements SnapshotStore {

    public static final String DEFAULT_LOCATION = "snapshots/";
    private static final Pattern PUZZLE_ID = Pattern.compile("[A-Za-z0-9_-]+");

    private final ObjectMapper mapper;
    private final String location;
    private final Map<String, Optional<ExternalResult>> cache = new ConcurrentHashMap<>();

    @Autowired
    public ClasspathSnapshotStore(ObjectMapper mapper) {
        this(mapper, DEFAULT_LOCATION);
    }

    // Για tests: άλλος φάκελος
    public ClasspathSnapshotStore(ObjectMapper mapper, String location) {
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.location = Objects.requireNonNull(location, "location");
    }

    @Override
    public Optional<ExternalResult> forPuzzle(String puzzleId) {
        if (puzzleId == null || !PUZZLE_ID.matcher(puzzleId).matches()) {
            throw new IllegalArgumentException("Invalid puzzle id: " + puzzleId);
        }
        return cache.computeIfAbsent(puzzleId, this::load);
    }

    private Optional<ExternalResult> load(String puzzleId) {
        ClassPathResource resource = new ClassPathResource(location + puzzleId + ".json");
        if (!resource.exists()) {
            return Optional.empty();
        }
        try (InputStream in = resource.getInputStream()) {
            return Optional.of(mapper.readValue(in, ExternalResult.class));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read snapshot " + puzzleId, e);
        } catch (JacksonException e) {
            throw new IllegalStateException("Invalid snapshot '" + puzzleId + "': " + e.getMessage(), e);
        }
    }
}