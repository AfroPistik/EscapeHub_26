CREATE TABLE journal_notes (
                               id          BIGSERIAL PRIMARY KEY,
                               session_id  BIGINT        NOT NULL
                                   REFERENCES mission_sessions(id) ON DELETE CASCADE,
                               evidence_id VARCHAR(100),
                               author_id   BIGINT        NOT NULL
                                   REFERENCES users(id),
                               content     VARCHAR(2000) NOT NULL,
                               created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_journal_notes_session ON journal_notes (session_id);

CREATE TABLE evidence_links (
                                id                 BIGSERIAL PRIMARY KEY,
                                session_id         BIGINT       NOT NULL
                                    REFERENCES mission_sessions(id) ON DELETE CASCADE,
                                first_evidence_id  VARCHAR(100) NOT NULL,
                                second_evidence_id VARCHAR(100) NOT NULL,
                                label              VARCHAR(500),
                                created_by         BIGINT       NOT NULL
                                    REFERENCES users(id),
                                created_at         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                                version            BIGINT       NOT NULL DEFAULT 0,
                                CONSTRAINT uq_evidence_links_pair
                                    UNIQUE (session_id, first_evidence_id, second_evidence_id),
                                CONSTRAINT chk_evidence_links_distinct
                                    CHECK (first_evidence_id <> second_evidence_id)
);

-- Το (A,B) και το (B,A) στο ίδιο session θεωρούνται η ίδια σύνδεση.
CREATE UNIQUE INDEX uq_evidence_links_unordered_pair
    ON evidence_links (session_id,
                       LEAST(first_evidence_id, second_evidence_id),
                       GREATEST(first_evidence_id, second_evidence_id));

CREATE INDEX idx_evidence_links_session ON evidence_links (session_id);