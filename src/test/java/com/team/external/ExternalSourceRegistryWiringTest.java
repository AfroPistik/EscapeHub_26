package com.team.external;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.team.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ExternalSourceRegistryWiringTest extends IntegrationTestBase {

    @Autowired
    private ExternalSourceRegistry registry;

    @Test
    void registryIsCreatedEvenWithoutAnySource() {
        assertNotNull(registry);
    }
}