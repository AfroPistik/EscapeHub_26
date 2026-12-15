CREATE TABLE evidence_links (
                                id                 BIGSERIAL PRIMARY KEY,
                                session_id         BIGINT       NOT NULL,
                                first_evidence_id  VARCHAR(100) NOT NULL,
                                second_evidence_id VARCHAR(100) NOT NULL,
                                label              VARCHAR(500),
                                created_by         BIGINT       NOT NULL,
                                created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
                                version            BIGINT       NOT NULL DEFAULT 0,
                                CONSTRAINT uq_evidence_links_pair UNIQUE (session_id, first_evidence_id, second_evidence_id),
                                CONSTRAINT ck_evidence_links_distinct CHECK (first_evidence_id <> second_evidence_id)
);

CREATE INDEX idx_evidence_links_session ON evidence_links (session_id);