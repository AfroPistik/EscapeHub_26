package com.team.journal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "journal_entry")
public class JournalEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, updatable = false)
    private long sessionId;

    @Column(name = "evidence_id", nullable = false, updatable = false)
    private String evidenceId;

    @Column(name = "added_by", nullable = false, updatable = false)
    private long addedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected JournalEntry() {
        // JPA
    }

    public JournalEntry(long sessionId, String evidenceId, long addedBy) {
        this.sessionId = sessionId;
        this.evidenceId = evidenceId;
        this.addedBy = addedBy;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public long getSessionId() { return sessionId; }
    public String getEvidenceId() { return evidenceId; }
    public long getAddedBy() { return addedBy; }
    public Instant getCreatedAt() { return createdAt; }
}