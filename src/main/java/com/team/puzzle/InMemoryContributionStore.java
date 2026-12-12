package com.team.puzzle;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Υλοποίηση στη μνήμη. Η κατάσταση χάνεται με επανεκκίνηση και δεν μοιράζεται
 * ανάμεσα σε πολλά instances· αντικαθίσταται αργότερα με υλοποίηση βάσης χωρίς
 * αλλαγή στο {@link CollaborativePuzzleType}.
 */
@Component
public class InMemoryContributionStore implements ContributionStore {

    private record Key(long sessionId, String puzzleId) {
    }

    private final Map<Key, Map<String, Contribution>> data = new HashMap<>();

    @Override
    public synchronized Map<String, Contribution> record(
            long sessionId, String puzzleId, long userId, String partId, String value) {
        Map<String, Contribution> parts =
                data.computeIfAbsent(new Key(sessionId, puzzleId), k -> new LinkedHashMap<>());
        boolean usedAnotherPart = parts.entrySet().stream()
                .anyMatch(e -> !e.getKey().equals(partId) && e.getValue().userId() == userId);
        if (usedAnotherPart) {
            throw new IllegalStateException("Player already contributed to another part");
        }
        parts.put(partId, new Contribution(userId, value));
        return new LinkedHashMap<>(parts);
    }
}
