package com.team.external;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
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

    /** live είναι null όταν το status είναι UNAVAILABLE. Περιέχει ολόκληρη τη live απάντηση, για ενημέρωση. */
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
     * Συγκρίνει το snapshot με τη ζωντανή απάντηση, για ενημέρωση και επικύρωση. Συγκρίνει μόνο τις
     * οντότητες που ξέρει το snapshot (ίδιοι κανόνες με το SnapshotRefreshTool). Η απάντηση περνά από
     * το μητρώο πηγών, άρα μπορεί να προέρχεται από την cache τους (έως 10 λεπτά) και να μην είναι
     * πάντα πραγματικά «live». Δεν επηρεάζει το {@link #resolve}: αν η πηγή δεν απαντά, UNAVAILABLE.
     */
    public LiveCheck checkAgainstLive(String puzzleId) {
        ExternalResult snapshot = snapshots.forPuzzle(puzzleId).orElseThrow(
                () -> new IllegalStateException("No snapshot for puzzle '" + puzzleId + "'"));
        try {
            ExternalResult live = registry.get(snapshot.source()).lookup(snapshot.query());
            List<ExternalEntity> known = SnapshotComparison.knownEntities(snapshot, live);
            boolean same = SnapshotComparison.sameContent(snapshot.entities(), known);
            return new LiveCheck(same ? LiveStatus.MATCH : LiveStatus.DIFFERS, snapshot, live);
        } catch (ExternalSourceException e) {
            LOG.warn("Live check for puzzle '{}' unavailable: {}", puzzleId, e.kind());
            return new LiveCheck(LiveStatus.UNAVAILABLE, snapshot, null);
        }
    }
}