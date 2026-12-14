
package com.team.puzzle;

import com.team.external.ExternalEntity;
import com.team.external.ExternalResult;
import java.time.Instant;
import java.util.List;
import java.util.Map;


/**
 * Απάντηση της αναζήτησης ενός παίκτη σε εξωτερική πηγή (Wikidata, Open Library).
 *
 * @param source      η πηγή που απάντησε, π.χ. "wikidata"
 * @param type        τι αναζητήθηκε: PERSON ή BOOK
 * @param term        ο όρος αναζήτησης
 * @param retrievedAt πότε λήφθηκε η απάντηση
 * @param results     τα αποτελέσματα· κενή λίστα αν δεν βρέθηκε τίποτα
 */


public record LookupResponse(String source, String type, String term, Instant retrievedAt, List<Item> results) {

    public LookupResponse {
        results = results == null ? List.of() : List.copyOf(results);
    }

    /** Ένα αποτέλεσμα (πρόσωπο ή βιβλίο) με τις ιδιότητές του. */
    public record Item(String id, String label, String description, Map<String, List<String>> properties) {
    }

    static LookupResponse from(ExternalResult result) {
        List<Item> items = result.entities().stream().map(LookupResponse::toItem).toList();
        return new LookupResponse(result.source(), result.query().type().name(), result.query().term(),
                result.retrievedAt(), items);
    }

    private static Item toItem(ExternalEntity entity) {
        return new Item(entity.id(), entity.label(), entity.description(), entity.properties());
    }
}
