
package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.team.IntegrationTestBase;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ExternalSourceRegistryWiringTest extends IntegrationTestBase {

    @Autowired
    private ExternalSourceRegistry registry;

    @Test
    void registryIsCreatedEvenWithoutAnySource() {
        assertNotNull(registry);
    }

    @Test
    void registryContainsBothSourcesDecoratedWithResilience() {
        assertEquals(Set.of("openlibrary", "wikidata"), registry.names());
        assertInstanceOf(ResilientExternalSource.class, registry.get("wikidata"));
        assertInstanceOf(ResilientExternalSource.class, registry.get("openlibrary"));
    }
}
