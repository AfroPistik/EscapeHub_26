package com.team.external;

import java.util.Objects;

/**
 * Ερώτημα προς μια εξωτερική πηγή: τι ψάχνουμε (type) και με ποιον όρο (term).
 * Η πηγή (π.χ. wikidata) δεν είναι μέρος του ερωτήματος· τη διαλέγει ο καλών
 * από το {@link ExternalSourceRegistry}.
 */
public record ExternalQuery(ExternalQueryType type, String term) {

    public ExternalQuery {
        Objects.requireNonNull(type, "type");
        if (term == null || term.isBlank()) {
            throw new IllegalArgumentException("term must not be blank");
        }
        term = term.strip();
    }
}