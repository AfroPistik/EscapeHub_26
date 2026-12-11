ALTER TABLE mission_sessions
    ADD COLUMN revealed_evidence_ids TEXT[] NOT NULL DEFAULT '{}',
    ADD COLUMN unlocked_stage_ids    TEXT[] NOT NULL DEFAULT '{}',
    ADD COLUMN solved_puzzle_ids     TEXT[] NOT NULL DEFAULT '{}';