-- E6-S3: πρόοδος γρίφων διαδοχικών ενεργειών. Κοινή για όλη την ομάδα (ανά session και γρίφο).
CREATE TABLE sequence_progress (
                                   session_id      BIGINT       NOT NULL REFERENCES mission_sessions(id) ON DELETE CASCADE,
                                   puzzle_id       VARCHAR(100) NOT NULL,
                                   completed_steps INTEGER      NOT NULL DEFAULT 0 CHECK (completed_steps >= 0),
                                   updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
                                   PRIMARY KEY (session_id, puzzle_id)
);

