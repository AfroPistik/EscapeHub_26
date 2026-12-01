package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ExternalSourceRegistryTest {

    private final MockExternalSource wikidata = new MockExternalSource("wikidata");
    private final MockExternalSource openLibrary = new MockExternalSource("openlibrary");

    @Test
    void findsSourceByNameIgnoringCase() {
        ExternalSourceRegistry registry = new ExternalSourceRegistry(List.of(wikidata, openLibrary));
        assertSame(wikidata, registry.get("WikiData"));
        assertSame(openLibrary, registry.find(" openlibrary ").orElseThrow());
    }

    @Test
    void unknownNameGivesUnknownSourceError() {
        ExternalSourceRegistry registry = new ExternalSourceRegistry(List.of(wikidata));
        ExternalSourceException e = assertThrows(ExternalSourceException.class, () -> registry.get("nope"));
        assertEquals(ExternalSourceException.Kind.UNKNOWN_SOURCE, e.kind());
    }

    @Test
    void findWithNullOrUnknownNameIsEmpty() {
        ExternalSourceRegistry registry = new ExternalSourceRegistry(List.of(wikidata));
        assertTrue(registry.find(null).isEmpty());
        assertTrue(registry.find("nope").isEmpty());
    }

    @Test
    void namesAreSorted() {
        ExternalSourceRegistry registry = new ExternalSourceRegistry(List.of(openLibrary, wikidata));
        assertEquals(Set.of("openlibrary", "wikidata"), registry.names());
        assertEquals(List.of("openlibrary", "wikidata"), List.copyOf(registry.names()));
    }

    @Test
    void duplicateNamesStopTheApplication() {
        List<ExternalSource> duplicates = List.of(wikidata, new MockExternalSource("WIKIDATA"));
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> new ExternalSourceRegistry(duplicates));
        assertTrue(e.getMessage().contains("wikidata"));
    }

    @Test
    void sourceWithoutNameStopsTheApplication() {
        List<ExternalSource> unnamed = List.of(new MockExternalSource(" "));
        assertThrows(IllegalStateException.class, () -> new ExternalSourceRegistry(unnamed));
    }

    @Test
    void registryWorksWithNoSources() {
        ExternalSourceRegistry registry = new ExternalSourceRegistry(List.<ExternalSource>of());
        assertTrue(registry.names().isEmpty());
    }
}