-- E4-S1: shared evidence journal.
CREATE TABLE journal_entries (
                                 id          BIGSERIAL    PRIMARY KEY,
                                 session_id  BIGINT       NOT NULL REFERENCES mission_sessions(id) ON DELETE CASCADE,
                                 evidence_id VARCHAR(100) NOT NULL,
                                 added_by    BIGINT       NOT NULL REFERENCES users(id),
                                 created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- Το ίδιο στοιχείο μπαίνει μία φορά ανά session (και προστατεύει από race).
                                 CONSTRAINT uq_journal_entries_session_evidence UNIQUE (session_id, evidence_id)
);

CREATE INDEX idx_journal_entries_session
    ON journal_entries (session_id, created_at, id);