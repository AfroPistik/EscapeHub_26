-- E6-S4: συνεισφορές μελών σε γρίφους συνεργασίας (ανά session και γρίφο).
-- Ο πίνακας collaborative_progress χρησιμεύει ως "κλειδί" για το κλείδωμα (FOR UPDATE).
CREATE TABLE collaborative_progress (
    session_id BIGINT       NOT NULL REFERENCES mission_sessions(id) ON DELETE CASCADE,
    puzzle_id  VARCHAR(100) NOT NULL,
    PRIMARY KEY (session_id, puzzle_id)
);

CREATE TABLE collaborative_contributions (
    session_id BIGINT       NOT NULL,
    puzzle_id  VARCHAR(100) NOT NULL,
    part_id    VARCHAR(20)  NOT NULL,
    user_id    BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    piece      VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (session_id, puzzle_id, part_id),
    -- Ένας χρήστης δίνει το πολύ ένα κομμάτι ανά γρίφο.
    UNIQUE (session_id, puzzle_id, user_id),
    FOREIGN KEY (session_id, puzzle_id)
        REFERENCES collaborative_progress (session_id, puzzle_id) ON DELETE CASCADE
);

