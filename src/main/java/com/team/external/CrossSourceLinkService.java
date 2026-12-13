package com.team.external;

import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Μεταφέρει ένα εύρημα από τη μία εξωτερική πηγή στην άλλη (E5-S7).
 *
 * <p>Διαδρομή: τίτλος βιβλίου → Open Library (συγγραφέας) → Wikidata (πρόσωπο και σχέσεις).
 * Παράδειγμα: «Frankenstein» → «Mary Shelley» → γονείς και σύζυγος από το Wikidata.
 *
 * <p>Η κλάση εξαρτάται μόνο από το {@link ExternalSourceRegistry}, όχι από συγκεκριμένο client,
 * άρα στα tests χρησιμοποιούνται {@code MockExternalSource}.
 */
@Service
public final class CrossSourceLinkService {

    /** Το όνομα με το οποίο πρέπει να δηλωθεί ο Open Library client (E5-S3). */
    public static final String BOOK_SOURCE = "openlibrary";

    /** Το όνομα του Wikidata client. */
    public static final String PERSON_SOURCE = WikidataExternalSource.SOURCE_NAME;

    /** Το κλειδί της ιδιότητας με τον συγγραφέα στην οντότητα βιβλίου (δες ExternalEntity). */
    public static final String AUTHOR_PROPERTY = "author";

    private final ExternalSourceRegistry registry;

    public CrossSourceLinkService(ExternalSourceRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    /**
     * Βρίσκει το βιβλίο στο Open Library και μετά τον συγγραφέα του στο Wikidata.
     *
     * @param bookTitle ο τίτλος του βιβλίου
     * @return το συνδυασμένο εύρημα, ή κενό αν δεν βρέθηκε βιβλίο, συγγραφέας ή πρόσωπο
     * @throws ExternalSourceException αν αποτύχει κάποια από τις δύο πηγές
     *         (δεν την καταπίνουμε, την αντιστοιχίζει σε HTTP 502/503 το E5-S5)
     */
    public Optional<AuthorLink> findAuthorOfBook(String bookTitle) {
        ExternalQuery bookQuery = new ExternalQuery(ExternalQueryType.BOOK, bookTitle);
        ExternalResult bookResult = registry.get(BOOK_SOURCE).lookup(bookQuery);

        Optional<ExternalEntity> book = bookResult.first();
        if (book.isEmpty()) {
            return Optional.empty();
        }

        Optional<String> authorName = book.get().values(AUTHOR_PROPERTY).stream()
                .filter(name -> name != null && !name.isBlank())
                .findFirst();
        if (authorName.isEmpty()) {
            return Optional.empty();
        }

        ExternalQuery personQuery = new ExternalQuery(ExternalQueryType.PERSON, authorName.get());
        ExternalResult personResult = registry.get(PERSON_SOURCE).lookup(personQuery);

        return personResult.first()
                .map(person -> new AuthorLink(book.get(), authorName.get(), person));
    }
}