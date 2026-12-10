package com.team.journal.internal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record AddJournalEntryRequest(@NotBlank @Size(max = 100) String evidenceId) {
}