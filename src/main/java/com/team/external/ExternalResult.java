package com.team.external;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Η απάντηση μιας πηγής σε ένα ερώτημα. Κενή λίστα οντοτήτων σημαίνει ότι η πηγή
 * απάντησε αλλά δεν βρήκε τίποτα (δεν είναι σφάλμα).
 * Το retrievedAt χρησιμεύει και για τα snapshots (ημερομηνία λήψης).
 */
public record ExternalResult(String source, ExternalQuery query,
                             List<ExternalEntity> entities, Instant retrievedAt) {

    public ExternalResult {
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("source must not be blank");
        }
        Objects.requireNonNull(query, "query");
        Objects.requireNonNull(retrievedAt, "retrievedAt");
        entities = entities == null ? List.of() : List.copyOf(entities);
    }

    /** Απάντηση χωρίς αποτελέσματα. */
    public static ExternalResult empty(String source, ExternalQuery query, Instant retrievedAt) {
        return new ExternalResult(source, query, List.of(), retrievedAt);
    }

    public boolean isEmpty() {
        return entities.isEmpty();
    }

    /** Το πρώτο (καλύτερο) αποτέλεσμα, αν υπάρχει. */
    public Optional<ExternalEntity> first() {
        return entities.stream().findFirst();
    }
}