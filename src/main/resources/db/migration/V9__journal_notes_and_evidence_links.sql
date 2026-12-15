CREATE TABLE journal_notes (
                               id          BIGSERIAL PRIMARY KEY,
                               session_id  BIGINT       NOT NULL,
                               evidence_id VARCHAR(100),
                               author_id   BIGINT       NOT NULL,
                               text        VARCHAR(2000) NOT NULL,
                               created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_journal_notes_session ON journal_notes (session_id);