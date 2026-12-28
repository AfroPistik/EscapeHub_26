package com.team.external;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * Πραγματική κλήση στο Wikidata. Εκτός του βασικού CI: τρέχει μόνο με {@code -Plive-api-tests}.
 * Μπορεί να αποτύχει χωρίς δικό μας λάθος (δίκτυο, όρια, αλλαγές στα δεδομένα).
 */
@Tag("live-api")
class WikidataLiveApiTest {

    private final WikidataExternalSource source = new WikidataExternalSource(JsonMapper.builder().build());

    @Test
    void maryShelleyHasHerHusbandAsSpouse() {
        ExternalResult result = source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley"));

        assertFalse(result.isEmpty(), "το Wikidata δεν επέστρεψε κανένα πρόσωπο");
        assertTrue(result.entities().stream()
                .anyMatch(entity -> entity.values("spouse").contains("Percy Bysshe Shelley")));
    }

    @Test
    void unknownPersonGivesAnEmptyResultAndNotAnError() {
        ExternalResult result = source.lookup(
                new ExternalQuery(ExternalQueryType.PERSON, "Zzzxqv Nonexistent Person 918273"));

        assertTrue(result.isEmpty());
    }
}