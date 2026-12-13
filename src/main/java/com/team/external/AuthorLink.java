package com.team.external;

import java.util.List;
import java.util.Objects;

/**
 * Το εύρημα που συνδέει δύο πηγές: ένα βιβλίο (Open Library), ο συγγραφέας του
 * και το πρόσωπο του συγγραφέα στο Wikidata.
 */
public record AuthorLink(ExternalEntity book, String authorName, ExternalEntity person) {

    public AuthorLink {
        Objects.requireNonNull(book, "book");
        Objects.requireNonNull(person, "person");
        if (authorName == null || authorName.isBlank()) {
            throw new IllegalArgumentException("authorName must not be blank");
        }
    }

    /** Οι γονείς του συγγραφέα όπως τους επιστρέφει το Wikidata. */
    public List<String> parents() {
        return person.values("parent");
    }

    /** Οι σύζυγοι του συγγραφέα όπως τους επιστρέφει το Wikidata. */
    public List<String> spouses() {
        return person.values("spouse");
    }
}