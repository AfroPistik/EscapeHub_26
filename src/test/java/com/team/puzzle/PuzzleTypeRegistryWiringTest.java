package com.team.puzzle;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.team.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PuzzleTypeRegistryWiringTest extends IntegrationTestBase {

    @Autowired
    private PuzzleTypeRegistry registry;

    @Test
    void textAnswerIsRegisteredAutomatically() {
        assertTrue(registry.names().contains("text-answer"));
    }
}

