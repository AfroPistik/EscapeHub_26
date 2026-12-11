package com.team.external;

import java.util.Map;

public final class ExternalSourceMessages {

    private static final Map<ExternalSourceException.Kind, String> FRIENDLY_MESSAGES = Map.of(
            ExternalSourceException.Kind.RATE_LIMITED,
            "Πολλά αιτήματα προς την εξωτερική υπηρεσία. Δοκιμάστε ξανά σε λίγο.",
            ExternalSourceException.Kind.TIMEOUT,
            "Η εξωτερική υπηρεσία δεν απάντησε έγκαιρα. Δοκιμάστε ξανά σε λίγο.",
            ExternalSourceException.Kind.UPSTREAM_ERROR,
            "Προέκυψε σφάλμα κατά την επικοινωνία με την εξωτερική υπηρεσία.",
            ExternalSourceException.Kind.INVALID_RESPONSE,
            "Η εξωτερική υπηρεσία επέστρεψε μη έγκυρη απάντηση.",
            ExternalSourceException.Kind.UNKNOWN_SOURCE,
            "Η ζητούμενη εξωτερική πηγή δεν υποστηρίζεται."
    );

    private ExternalSourceMessages() {
    }

    public static String friendlyMessage(ExternalSourceException.Kind kind) {
        return FRIENDLY_MESSAGES.getOrDefault(
                kind,
                "Η εξωτερική υπηρεσία δεν είναι διαθέσιμη αυτή τη στιγμή."
        );
    }
}