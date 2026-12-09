package com.team.journal.api;

import java.time.Instant;

public record JournalEntryView(
        long id,
        long sessionId,
        String evidenceId,
        long addedByUserId,
        Instant createdAt) {}