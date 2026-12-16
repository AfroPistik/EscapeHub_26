package com.team.journal.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;

/** Σύνδεση δύο στοιχείων του ημερολογίου. Το ζεύγος είναι ήδη κανονικοποιημένο από το EvidenceLinkGraph.edge(...). */
@Entity
@Table(
        name = "evidence_links",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_evidence_links_pair",
                columnNames = {"session_id", "first_evidence_id", "second_evidence_id"})
)
class EvidenceLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, updatable = false)
    private long sessionId;

    @Column(name = "first_evidence_id", nullable = false, updatable = false, length = 100)
    private String firstEvidenceId;

    @Column(name = "second_evidence_id", nullable = false, updatable = false, length = 100)
    private String secondEvidenceId;

    @Column(name = "label", length = 500)
    private String label;

    @Column(name = "created_by", nullable = false, updatable = false)
    private long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Προετοιμασία για Ε4-S4 (optimistic locking). */
    @Version
    private Long version;

    protected EvidenceLink() {
        // για το JPA
    }

    EvidenceLink(long sessionId, EvidenceLinkGraph.Edge edge, String label,
                 long createdBy, Instant createdAt) {
        this.sessionId = sessionId;
        this.firstEvidenceId = edge.first();
        this.secondEvidenceId = edge.second();
        this.label = label;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    Long getId() { return id; }
    long getSessionId() { return sessionId; }
    String getFirstEvidenceId() { return firstEvidenceId; }
    String getSecondEvidenceId() { return secondEvidenceId; }
    String getLabel() { return label; }
    long getCreatedBy() { return createdBy; }
    Instant getCreatedAt() { return createdAt; }
    Long getVersion() { return version; }
}