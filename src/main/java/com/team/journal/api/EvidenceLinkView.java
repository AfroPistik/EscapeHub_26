package com.team.journal.api;

import java.time.Instant;

/**
 * Σύνδεση δύο στοιχείων (π.χ. «Mary Shelley ↔ Frankenstein»). Η σύνδεση δεν έχει κατεύθυνση:
 * τα ids επιστρέφονται πάντα σε αλφαβητική σειρά (first &lt; second).
 */
public record EvidenceLinkView(
        long id,
        long sessionId,
        String firstEvidenceId,
        String secondEvidenceId,
        String label,
        long createdByUserId,
        Instant createdAt) {
}
