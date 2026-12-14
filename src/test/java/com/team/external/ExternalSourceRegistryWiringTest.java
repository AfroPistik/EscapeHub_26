
package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import com.team.IntegrationTestBase;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ExternalSourceRegistryWiringTest extends IntegrationTestBase {

    @Autowired
    private ExternalSourceRegistry registry;

    @Test
    void registryContainsBothSources() {
        assertEquals(Set.of("openlibrary", "wikidata"), registry.names());
    }

    @Test
    void sourcesAreWrappedWithCache() {
        assertInstanceOf(CachedExternalSource.class, registry.get("wikidata"));
        assertInstanceOf(CachedExternalSource.class, registry.get("openlibrary"));
    }

    @Test
    void registryContainsBothSourcesDecoratedWithResilience() {
        assertEquals(Set.of("openlibrary", "wikidata"), registry.names());
        assertInstanceOf(ResilientExternalSource.class, registry.get("wikidata"));
        assertInstanceOf(ResilientExternalSource.class, registry.get("openlibrary"));
    }
}
