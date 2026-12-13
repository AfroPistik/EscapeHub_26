package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CrossSourceLinkServiceTest {

    private static final ExternalQuery BOOK_QUERY =
            new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein");
    private static final ExternalQuery PERSON_QUERY =
            new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley");

    private static final ExternalEntity BOOK = new ExternalEntity("OL1W", "Frankenstein", "",
            Map.of("author", List.of("Mary Shelley"), "firstPublishYear", List.of("1818")));
    private static final ExternalEntity PERSON = new ExternalEntity("Q123", "Mary Shelley", "",
            Map.of("parent", List.of("William Godwin", "Mary Wollstonecraft"),
                    "spouse", List.of("Percy Bysshe Shelley")));

    private final MockExternalSource openLibrary = new MockExternalSource("openlibrary");
    private final MockExternalSource wikidata = new MockExternalSource("wikidata");

    private CrossSourceLinkService service() {
        return new CrossSourceLinkService(new ExternalSourceRegistry(List.of(openLibrary, wikidata)));
    }

    @Test
    void carriesTheAuthorFromOpenLibraryToWikidata() {
        openLibrary.respondWith(BOOK_QUERY, List.of(BOOK));
        wikidata.respondWith(PERSON_QUERY, List.of(PERSON));

        AuthorLink link = service().findAuthorOfBook("Frankenstein").orElseThrow();

        assertEquals("Mary Shelley", link.authorName());
        assertEquals(List.of("William Godwin", "Mary Wollstonecraft"), link.parents());
        assertEquals(List.of("Percy Bysshe Shelley"), link.spouses());
        // Η απόδειξη της διαδρομής: το όνομα από την πρώτη πηγή έγινε ερώτημα στη δεύτερη.
        assertEquals(List.of(BOOK_QUERY), openLibrary.calls());
        assertEquals(List.of(PERSON_QUERY), wikidata.calls());
    }

    @Test
    void returnsEmptyWhenTheBookIsNotFound() {
        assertTrue(service().findAuthorOfBook("Frankenstein").isEmpty());
        assertTrue(wikidata.calls().isEmpty());
    }

    @Test
    void returnsEmptyWhenTheBookHasNoAuthor() {
        ExternalEntity noAuthor = new ExternalEntity("OL2W", "Frankenstein", "", Map.of());
        openLibrary.respondWith(BOOK_QUERY, List.of(noAuthor));

        assertTrue(service().findAuthorOfBook("Frankenstein").isEmpty());
        assertTrue(wikidata.calls().isEmpty());
    }

    @Test
    void returnsEmptyWhenTheAuthorIsNotInWikidata() {
        openLibrary.respondWith(BOOK_QUERY, List.of(BOOK));

        assertTrue(service().findAuthorOfBook("Frankenstein").isEmpty());
        assertEquals(List.of(PERSON_QUERY), wikidata.calls());
    }

    @Test
    void doesNotSwallowFailuresOfTheSecondSource() {
        openLibrary.respondWith(BOOK_QUERY, List.of(BOOK));
        wikidata.failWith(new ExternalSourceException(ExternalSourceException.Kind.TIMEOUT, "simulated"));

        ExternalSourceException e = assertThrows(ExternalSourceException.class,
                () -> service().findAuthorOfBook("Frankenstein"));
        assertEquals(ExternalSourceException.Kind.TIMEOUT, e.kind());
    }

    @Test
    void failsClearlyWhenASourceIsNotRegistered() {
        CrossSourceLinkService onlyWikidata =
                new CrossSourceLinkService(new ExternalSourceRegistry(List.of(wikidata)));

        ExternalSourceException e = assertThrows(ExternalSourceException.class,
                () -> onlyWikidata.findAuthorOfBook("Frankenstein"));
        assertEquals(ExternalSourceException.Kind.UNKNOWN_SOURCE, e.kind());
    }

    @Test
    void rejectsBlankTitle() {
        assertThrows(IllegalArgumentException.class, () -> service().findAuthorOfBook(" "));
    }
}