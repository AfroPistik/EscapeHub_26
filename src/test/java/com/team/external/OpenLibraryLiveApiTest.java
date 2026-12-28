package com.team.external;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Πραγματική κλήση στο Open Library. Εκτός του βασικού CI: τρέχει μόνο με {@code -Plive-api-tests}. */
@Tag("live-api")
class OpenLibraryLiveApiTest {

    private final OpenLibraryExternalSource source = new OpenLibraryExternalSource(JsonMapper.builder().build());

    @Test
    void theModernPrometheusIsFrankensteinBy1818() {
        ExternalResult result = source.lookup(new ExternalQuery(ExternalQueryType.BOOK, "The Modern Prometheus"));

        assertFalse(result.isEmpty(), "το Open Library δεν επέστρεψε κανένα βιβλίο");
        assertTrue(result.entities().stream().anyMatch(book ->
                book.values("author").stream().anyMatch(name -> name.contains("Shelley"))
                        && book.values("firstPublishYear").contains("1818")));
    }

    @Test
    void unknownBookGivesAnEmptyResultAndNotAnError() {
        ExternalResult result = source.lookup(
                new ExternalQuery(ExternalQueryType.BOOK, "Zzzxqv Nonexistent Book 918273"));

        assertTrue(result.isEmpty());
    }
}