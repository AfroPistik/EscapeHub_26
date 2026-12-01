package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ExternalResultTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final ExternalQuery QUERY = new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley");

    private static ExternalEntity entity() {
        return new ExternalEntity("Q47152", "Mary Shelley", "Βρετανή συγγραφέας",
                Map.of("parent", List.of("William Godwin", "Mary Wollstonecraft")));
    }

    @Test
    void emptyResultHasNoEntities() {
        ExternalResult result = ExternalResult.empty("wikidata", QUERY, NOW);
        assertTrue(result.isEmpty());
        assertTrue(result.first().isEmpty());
    }

    @Test
    void firstReturnsTheFirstEntity() {
        ExternalResult result = new ExternalResult("wikidata", QUERY, List.of(entity()), NOW);
        assertFalse(result.isEmpty());
        assertEquals("Q47152", result.first().orElseThrow().id());
    }

    @Test
    void entitiesListCannotBeModified() {
        ExternalResult result = new ExternalResult("wikidata", QUERY, List.of(entity()), NOW);
        List<ExternalEntity> entities = result.entities();
        ExternalEntity extra = entity();
        assertThrows(UnsupportedOperationException.class, () -> entities.add(extra));
    }

    @Test
    void changingTheSourceListAfterwardsDoesNotAffectTheResult() {
        List<ExternalEntity> source = new ArrayList<>(List.of(entity()));
        ExternalResult result = new ExternalResult("wikidata", QUERY, source, NOW);
        source.clear();
        assertEquals(1, result.entities().size());
    }

    @Test
    void entityPropertiesAreCopiedAndReadable() {
        Map<String, List<String>> props = new HashMap<>();
        props.put("spouse", new ArrayList<>(List.of("Percy Shelley")));
        ExternalEntity e = new ExternalEntity("Q47152", "Mary Shelley", null, props);
        props.clear();
        assertEquals(List.of("Percy Shelley"), e.values("spouse"));
        assertEquals(List.of(), e.values("unknown"));
        assertEquals("", e.description());
    }

    @Test
    void blankSourceIsRejected() {
        List<ExternalEntity> none = List.of();
        assertThrows(IllegalArgumentException.class, () -> new ExternalResult(" ", QUERY, none, NOW));
    }
}