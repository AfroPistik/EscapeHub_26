
package com.team.puzzle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;


import com.team.external.ExternalEntity;
import com.team.external.ExternalResult;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClasspathSnapshotProviderTest {

    private final ClasspathSnapshotProvider provider = new ClasspathSnapshotProvider();
  

    @Test
    void readsExistingSnapshotFromClasspath() {
        ExternalResult result = provider.forPuzzle("villa-diodati-lookup-1816").orElseThrow();
        ExternalEntity person = result.first().orElseThrow();

        assertEquals("wikidata", result.source());
        assertEquals("Mary Shelley", person.label());
        assertEquals(List.of("Percy Bysshe Shelley"), person.values("spouse"));
    }

  
    @Test
    void unknownPuzzleGivesEmpty() {
        assertTrue(provider.forPuzzle("no-such-puzzle").isEmpty());
    }

    @Test
    void unsafeIdsGiveEmpty() {
        assertTrue(provider.forPuzzle(null).isEmpty());
        assertTrue(provider.forPuzzle("").isEmpty());
        assertTrue(provider.forPuzzle("../application").isEmpty());
        assertTrue(provider.forPuzzle("a/b").isEmpty());
    }
}
