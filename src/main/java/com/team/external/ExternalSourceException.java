package com.team.external;

import java.util.Objects;

/**
 * Κοινό σφάλμα για όλες τις εξωτερικές πηγές. Ο καλών βλέπει μόνο το είδος (kind)
 * και δεν εξαρτάται από HTTP κωδικούς ή εξαιρέσεις συγκεκριμένης βιβλιοθήκης.
 * Το μήνυμα είναι για τα logs και όχι για τον παίκτη· το UI δείχνει φιλικό μήνυμα ανά kind.
 */
public final class ExternalSourceException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Τι πήγε στραβά. */
    public enum Kind {
        /** Η πηγή δεν απάντησε εγκαίρως. */
        TIMEOUT,
        /** Η πηγή (ή το δικό μας όριο) απέρριψε το αίτημα λόγω υπερβολικών κλήσεων (429). */
        RATE_LIMITED,
        /** Σφάλμα της πηγής (5xx) ή αδυναμία σύνδεσης. */
        UPSTREAM_ERROR,
       /** Η πηγή απέρριψε το αίτημα με 4xx (εκτός 429): δεν ξαναδοκιμάζεται και δεν μετράει στο κύκλωμα. */
        UPSTREAM_REJECTED,
        /** Το κύκλωμα (circuit breaker) είναι ανοιχτό και η κλήση δεν έφτασε στην πηγή. */
        CIRCUIT_OPEN,
        /** Η απάντηση δεν ήταν έγκυρη (π.χ. μη έγκυρο JSON). */
        INVALID_RESPONSE,
        /** Δεν υπάρχει πηγή με αυτό το όνομα. */
        UNKNOWN_SOURCE
    }

    private final Kind kind;

    public ExternalSourceException(Kind kind, String message) {
        this(kind, message, null);
    }

    public ExternalSourceException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = Objects.requireNonNull(kind, "kind");
    }

    public Kind kind() {
        return kind;
    }
}