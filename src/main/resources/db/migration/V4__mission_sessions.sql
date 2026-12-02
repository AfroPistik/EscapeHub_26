CREATE TABLE mission_sessions (
                                  id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                  team_id    BIGINT       NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
                                  mission_id VARCHAR(100) NOT NULL,
                                  status     VARCHAR(20)  NOT NULL CHECK (status IN ('ACTIVE', 'COMPLETED')),
                                  started_by BIGINT       NOT NULL REFERENCES users(id),
                                  started_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_mission_sessions_team_id ON mission_sessions (team_id);
CREATE UNIQUE INDEX uq_mission_sessions_one_active ON mission_sessions (team_id, mission_id) WHERE status = 'ACTIVE';