-- E4-S1: κοινό ημερολόγιο στοιχείων.
CREATE TABLE journal_entries (
                                 id          BIGSERIAL    PRIMARY KEY,
                                 session_id  BIGINT       NOT NULL,
                                 evidence_id VARCHAR(100) NOT NULL,
                                 added_by    BIGINT       NOT NULL,
                                 created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_journal_entries_session
    ON journal_entries (session_id, created_at, id);