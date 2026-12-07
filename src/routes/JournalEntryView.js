package com.example.project.journal.dto;

import java.time.Instant;

public record JournalEntryView(
    String id,
    String sessionId,
    String evidenceId,
    String addedByUserId,
    Instant createdAt
) {}
