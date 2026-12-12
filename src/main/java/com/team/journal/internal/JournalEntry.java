package com.team.journal.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "journal_entries")
class JournalEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, updatable = false)
    private long sessionId;

    @Column(name = "evidence_id", nullable = false, updatable = false, length = 100)
    private String evidenceId;

    @Column(name = "added_by", nullable = false, updatable = false)
    private long addedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected JournalEntry() {
        // για το JPA
    }

    JournalEntry(long sessionId, String evidenceId, long addedBy, Instant createdAt) {
        this.sessionId = sessionId;
        this.evidenceId = evidenceId;
        this.addedBy = addedBy;
        this.createdAt = createdAt;
    }

    Long getId() { return id; }
    long getSessionId() { return sessionId; }
    String getEvidenceId() { return evidenceId; }
    long getAddedBy() { return addedBy; }
    Instant getCreatedAt() { return createdAt; }
}