package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ExternalQueryTest {

    @Test
    void stripsSurroundingWhitespaceFromTerm() {
        ExternalQuery query = new ExternalQuery(ExternalQueryType.PERSON, "  Mary Shelley ");
        assertEquals("Mary Shelley", query.term());
    }

    @Test
    void blankTermIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new ExternalQuery(ExternalQueryType.PERSON, "   "));
    }

    @Test
    void nullTermIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new ExternalQuery(ExternalQueryType.BOOK, null));
    }

    @Test
    void nullTypeIsRejected() {
        assertThrows(NullPointerException.class, () -> new ExternalQuery(null, "Frankenstein"));
    }

    @Test
    void equalQueriesAreEqual() {
        assertEquals(new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein"),
                new ExternalQuery(ExternalQueryType.BOOK, " Frankenstein "));
    }
}