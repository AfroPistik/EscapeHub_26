package com.team.external;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Δίνει τη σωστή απάντηση ενός γρίφου external-lookup (ADR 004).
 * <ul>
 *   <li>Snapshot-first: αν υπάρχει snapshot, η σωστή απάντηση είναι πάντα αυτό, χωρίς κλήση στο API.</li>
 *   <li>Fallback: μόνο αν δεν υπάρχει snapshot, γίνεται ζωντανή κλήση (αν δοθεί ερώτημα).</li>
 *   <li>Η ζωντανή κλήση για επικύρωση ({@link #checkAgainstLive}) δεν αλλάζει ποτέ το αποτέλεσμα.</li>
 * </ul>
 */
@Component
public final class SnapshotFirstResolver {

    private static final Logger LOG = LoggerFactory.getLogger(SnapshotFirstResolver.class);

    /** Από πού προήλθε η σωστή απάντηση. */
    public enum Origin { SNAPSHOT, LIVE_FALLBACK }

    /** Η σωστή απάντηση και η προέλευσή της. */
    public record Resolution(ExternalResult result, Origin origin) {
        public Resolution {
            Objects.requireNonNull(result, "result");
            Objects.requireNonNull(origin, "origin");
        }
    }

    /** Αποτέλεσμα σύγκρισης snapshot με τη ζωντανή απάντηση. */
    public enum LiveStatus { MATCH, DIFFERS, UNAVAILABLE }

    /** live είναι null όταν το status είναι UNAVAILABLE. */
    public record LiveCheck(LiveStatus status, ExternalResult snapshot, ExternalResult live) {
    }

    private final SnapshotStore snapshots;
    private final ExternalSourceRegistry registry;

    public SnapshotFirstResolver(SnapshotStore snapshots, ExternalSourceRegistry registry) {
        this.snapshots = Objects.requireNonNull(snapshots, "snapshots");
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    /** Μόνο από snapshot. Αν δεν υπάρχει, IllegalStateException (σφάλμα δεδομένων). */
    public Resolution resolve(String puzzleId) {
        return resolve(puzzleId, null, null);
    }

    /**
     * Snapshot-first. Αν δεν υπάρχει snapshot, ζητά ζωντανά από την πηγή {@code fallbackSource}.
     * Αν και η ζωντανή κλήση αποτύχει, ανεβαίνει το ExternalSourceException (το κάνει 502/503 το E5-S5).
     */
    public Resolution resolve(String puzzleId, String fallbackSource, ExternalQuery fallbackQuery) {
        Optional<ExternalResult> snapshot = snapshots.forPuzzle(puzzleId);
        if (snapshot.isPresent()) {
            return new Resolution(snapshot.get(), Origin.SNAPSHOT);
        }
        if (fallbackSource == null || fallbackQuery == null) {
            throw new IllegalStateException(
                    "No snapshot for puzzle '" + puzzleId + "' and no fallback query configured");
        }
        LOG.warn("No snapshot for puzzle '{}', falling back to live source '{}'", puzzleId, fallbackSource);
        ExternalResult live = registry.get(fallbackSource).lookup(fallbackQuery);
        return new Resolution(live, Origin.LIVE_FALLBACK);
    }

    /**
     * Συγκρίνει το snapshot με τη ζωντανή απάντηση, για ενημέρωση και επικύρωση.
     * Δεν επηρεάζει το {@link #resolve}: αν η πηγή δεν απαντά, επιστρέφει UNAVAILABLE.
     */
    public LiveCheck checkAgainstLive(String puzzleId) {
        ExternalResult snapshot = snapshots.forPuzzle(puzzleId).orElseThrow(
                () -> new IllegalStateException("No snapshot for puzzle '" + puzzleId + "'"));
        try {
            ExternalResult live = registry.get(snapshot.source()).lookup(snapshot.query());
            LiveStatus status = sameContent(snapshot, live) ? LiveStatus.MATCH : LiveStatus.DIFFERS;
            return new LiveCheck(status, snapshot, live);
        } catch (ExternalSourceException e) {
            LOG.warn("Live check for puzzle '{}' unavailable: {}", puzzleId, e.kind());
            return new LiveCheck(LiveStatus.UNAVAILABLE, snapshot, null);
        }
    }

    /** Ίδιες οντότητες και ιδιότητες, ανεξάρτητα από σειρά και από το retrievedAt. */
    static boolean sameContent(ExternalResult a, ExternalResult b) {
        return fingerprint(a).equals(fingerprint(b));
    }

    private static Set<String> fingerprint(ExternalResult result) {
        Set<String> out = new TreeSet<>();
        for (ExternalEntity entity : result.entities()) {
            Map<String, Set<String>> properties = new TreeMap<>();
            entity.properties().forEach((key, values) -> properties.put(key, new TreeSet<>(values)));
            out.add(entity.id() + "|" + entity.label() + "|" + properties);
        }
        return out;
    }
}