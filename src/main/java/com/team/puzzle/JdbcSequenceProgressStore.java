package com.team.puzzle;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Αποθήκευση στον πίνακα sequence_progress (migration V8). */
@Repository
public class JdbcSequenceProgressStore implements SequenceProgressStore {

    private final JdbcTemplate jdbc;

    public JdbcSequenceProgressStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int lockCompletedSteps(long sessionId, String puzzleId) {
        jdbc.update("""
                INSERT INTO sequence_progress (session_id, puzzle_id)
                VALUES (?, ?)
                ON CONFLICT (session_id, puzzle_id) DO NOTHING
                """, sessionId, puzzleId);
        Integer steps = jdbc.queryForObject("""
                SELECT completed_steps FROM sequence_progress
                WHERE session_id = ? AND puzzle_id = ?
                FOR UPDATE
                """, Integer.class, sessionId, puzzleId);
        return steps == null ? 0 : steps;
    }

    @Override
    public void saveCompletedSteps(long sessionId, String puzzleId, int completedSteps) {
        jdbc.update("""
                UPDATE sequence_progress SET completed_steps = ?, updated_at = now()
                WHERE session_id = ? AND puzzle_id = ?
                """, completedSteps, sessionId, puzzleId);
    }
}


