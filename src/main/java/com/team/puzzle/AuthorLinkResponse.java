package com.team.puzzle;

import com.team.external.AuthorLink;
import java.util.List;

/**
 * Απάντηση της συσχέτισης πηγών (E5-S7): βιβλίο από το Open Library, ο συγγραφέας του
 * και το πρόσωπο του συγγραφέα στο Wikidata.
 */
public record AuthorLinkResponse(String bookId, String bookTitle, String authorName,
                                 String personId, String personLabel, String personDescription,
                                 List<String> parents, List<String> spouses) {

    public AuthorLinkResponse {
        parents = parents == null ? List.of() : List.copyOf(parents);
        spouses = spouses == null ? List.of() : List.copyOf(spouses);
    }

    static AuthorLinkResponse from(AuthorLink link) {
        return new AuthorLinkResponse(
                link.book().id(), link.book().label(), link.authorName(),
                link.person().id(), link.person().label(), link.person().description(),
                link.parents(), link.spouses());
    }
}