package com.team.journal.api;

import java.time.Instant;

/** Σημείωση του ημερολογίου. Το evidenceId είναι null όταν η σημείωση είναι γενική (E4-S3). */
public record JournalNoteView(
        long id,
        long sessionId,
        String evidenceId,
        long authorUserId,
        String content,
        Instant createdAt) {
}
