package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MockExternalSourceTest {

    private static final ExternalQuery QUERY = new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein");

    @Test
    void returnsConfiguredEntitiesForTheQuery() {
        ExternalEntity book = new ExternalEntity("OL1W", "Frankenstein", "",
                Map.of("author", List.of("Mary Shelley"), "firstPublishYear", List.of("1818")));
        MockExternalSource source = new MockExternalSource("openlibrary").respondWith(QUERY, List.of(book));

        ExternalResult result = source.lookup(QUERY);

        assertEquals("openlibrary", result.source());
        assertEquals(List.of("Mary Shelley"), result.first().orElseThrow().values("author"));
    }

    @Test
    void returnsEmptyResultForUnknownQuery() {
        MockExternalSource source = new MockExternalSource("openlibrary");
        assertTrue(source.lookup(QUERY).isEmpty());
    }

    @Test
    void canSimulateFailures() {
        MockExternalSource source = new MockExternalSource("wikidata")
                .failWith(new ExternalSourceException(ExternalSourceException.Kind.TIMEOUT, "simulated"));
        ExternalSourceException e = assertThrows(ExternalSourceException.class, () -> source.lookup(QUERY));
        assertEquals(ExternalSourceException.Kind.TIMEOUT, e.kind());
    }

    @Test
    void remembersTheCalls() {
        MockExternalSource source = new MockExternalSource("wikidata");
        source.lookup(QUERY);
        assertEquals(List.of(QUERY), source.calls());
    }
}