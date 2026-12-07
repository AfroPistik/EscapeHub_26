CREATE TABLE IF NOT EXISTS journal_entry (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    session_id BIGINT NOT NULL REFERENCES sessions(id),
    evidence_id TEXT NOT NULL,
    added_by BIGINT NOT NULL REFERENCES users(id),
    added_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_journal_entry_session_evidence UNIQUE (session_id, evidence_id)
);

CREATE INDEX IF NOT EXISTS idx_journal_session
    ON journal_entry (session_id);
