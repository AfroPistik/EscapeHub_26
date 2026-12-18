package com.team.puzzle;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Αποθήκευση στους πίνακες collaborative_progress και collaborative_contributions (migration V11). */
@Repository
public class JdbcCollaborativeContributionStore implements CollaborativeContributionStore {

    private final JdbcTemplate jdbc;

    public JdbcCollaborativeContributionStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<String, Contribution> lockContributions(long sessionId, String puzzleId) {
        jdbc.update("""
                INSERT INTO collaborative_progress (session_id, puzzle_id)
                VALUES (?, ?)
                ON CONFLICT (session_id, puzzle_id) DO NOTHING
                """, sessionId, puzzleId);
        jdbc.queryForObject("""
                SELECT session_id FROM collaborative_progress
                WHERE session_id = ? AND puzzle_id = ?
                FOR UPDATE
                """, Long.class, sessionId, puzzleId);
        return contributions(sessionId, puzzleId);
    }

    @Override
    public Map<String, Contribution> contributions(long sessionId, String puzzleId) {
        Map<String, Contribution> result = new LinkedHashMap<>();
        jdbc.query("""
                SELECT part_id, user_id, piece FROM collaborative_contributions
                WHERE session_id = ? AND puzzle_id = ?
                ORDER BY part_id
                """, rs -> {
            result.put(rs.getString("part_id"), new Contribution(rs.getLong("user_id"), rs.getString("piece")));
        }, sessionId, puzzleId);
        return result;
    }

    @Override
    public void saveContribution(long sessionId, String puzzleId, String partId, long userId, String piece) {
        jdbc.update("""
                INSERT INTO collaborative_contributions (session_id, puzzle_id, part_id, user_id, piece)
                VALUES (?, ?, ?, ?, ?)
                """, sessionId, puzzleId, partId, userId, piece);
    }
}


