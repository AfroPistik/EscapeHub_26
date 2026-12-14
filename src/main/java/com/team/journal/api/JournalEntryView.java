package com.team.journal.api;

import java.time.Instant;

/** Η καταχώρηση του ημερολογίου όπως τη βλέπουν οι άλλοι (συμβόλαιο Squad 2). */
public record JournalEntryView(
        long id,
        long sessionId,
        String evidenceId,
        long addedByUserId,
        Instant createdAt) {
}