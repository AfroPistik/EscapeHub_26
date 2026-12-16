package com.team.journal.internal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Το evidenceId είναι προαιρετικό: χωρίς αυτό η σημείωση είναι γενική. */
record AddJournalNoteRequest(
        @Size(max = 100) String evidenceId,
        @NotBlank @Size(max = 2000) String content) {
}
