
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

        for (String name : registry.names()) {
            Object cached = registry.get(name);
            assertInstanceOf(CachedExternalSource.class, cached);

            Object resilient = org.springframework.test.util.ReflectionTestUtils
                    .getField(cached, "delegate");
            assertInstanceOf(ResilientExternalSource.class, resilient);

            Object limited = org.springframework.test.util.ReflectionTestUtils
                    .getField(resilient, "delegate");
            assertInstanceOf(RateLimitedExternalSource.class, limited);
        }
    }}
