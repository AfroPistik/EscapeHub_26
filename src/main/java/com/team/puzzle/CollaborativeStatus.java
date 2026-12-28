package com.team.puzzle;

import java.util.List;
import java.util.Map;

/**
 * Κατάσταση ενός γρίφου συνεργασίας για τον τρέχοντα χρήστη (E6-S4).
 *
 * @param puzzleId           ο γρίφος
 * @param state              NOT_STARTED, WAITING_FOR_PARTNER ή SOLVED
 * @param totalParts         πόσα κομμάτια χρειάζεται ο γρίφος
 * @param contributedPartIds ποια κομμάτια έχουν δοθεί (χωρίς τις τιμές τους)
 * @param myPartId           το κομμάτι του τρέχοντος χρήστη, ή null αν δεν έχει δώσει
 */
public record CollaborativeStatus(
        String puzzleId,
        State state,
        int totalParts,
        List<String> contributedPartIds,
        String myPartId
) {

    public enum State { NOT_STARTED, WAITING_FOR_PARTNER, SOLVED }

    public static CollaborativeStatus of(String puzzleId,
                                         List<String> partIds,
                                         Map<String, CollaborativeContributionStore.Contribution> contributions,
                                         long currentUserId,
                                         boolean solved) {
        List<String> contributed = partIds.stream().filter(contributions::containsKey).toList();
        String mine = contributions.entrySet().stream()
                .filter(entry -> entry.getValue().userId() == currentUserId)
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
        State state = solved ? State.SOLVED
                : contributed.isEmpty() ? State.NOT_STARTED : State.WAITING_FOR_PARTNER;
        return new CollaborativeStatus(puzzleId, state, partIds.size(), contributed, mine);
    }
}

