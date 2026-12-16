package com.team.journal.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "journal_notes")
class JournalNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, updatable = false)
    private long sessionId;

    @Column(name = "evidence_id", updatable = false, length = 100)
    private String evidenceId;

    @Column(name = "author_id", nullable = false, updatable = false)
    private long authorId;

    @Column(nullable = false, updatable = false, length = 2000)
    private String content;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected JournalNote() {
        // για το JPA
    }

    JournalNote(long sessionId, String evidenceId, long authorId, String content, Instant createdAt) {
        this.sessionId = sessionId;
        this.evidenceId = evidenceId;
        this.authorId = authorId;
        this.content = content;
        this.createdAt = createdAt;
    }

    Long getId() { return id; }
    long getSessionId() { return sessionId; }
    String getEvidenceId() { return evidenceId; }
    long getAuthorId() { return authorId; }
    String getContent() { return content; }
    Instant getCreatedAt() { return createdAt; }
}
