package com.team.external;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Μια οντότητα (πρόσωπο, βιβλίο) όπως την επιστρέφει μια πηγή, στο εσωτερικό μοντέλο μας.
 * Οι ιδιότητες είναι ονομασμένες λίστες τιμών, π.χ. "parent" → ["Όνομα 1", "Όνομα 2"],
 * "author" → ["Mary Shelley"], "firstPublishYear" → ["1818"].
 */
public record ExternalEntity(String id, String label, String description,
                             Map<String, List<String>> properties) {

    public ExternalEntity {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        if (label == null || label.isBlank()) {
            throw new IllegalArgumentException("label must not be blank");
        }
        description = description == null ? "" : description;
        properties = immutableCopy(properties);
    }

    /** Οι τιμές μιας ιδιότητας, ή κενή λίστα αν δεν υπάρχει. */
    public List<String> values(String property) {
        return properties.getOrDefault(property, List.of());
    }

    private static Map<String, List<String>> immutableCopy(Map<String, List<String>> source) {
        if (source == null) {
            return Map.of();
        }
        Map<String, List<String>> copy = new LinkedHashMap<>();
        source.forEach((key, values) -> copy.put(key, values == null ? List.of() : List.copyOf(values)));
        return Collections.unmodifiableMap(copy);
    }
}