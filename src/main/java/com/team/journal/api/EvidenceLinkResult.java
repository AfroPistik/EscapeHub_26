package com.team.journal.api;

import java.util.List;

/**
 * Αποτέλεσμα νέας σύνδεσης: η σύνδεση και τα στάδια που ξεκλείδωσαν επειδή οι συνδέσεις
 * μετράνε ως συνδυασμός στοιχείων (κενή λίστα αν η σύνδεση δεν ξεκλείδωσε κάτι).
 */
public record EvidenceLinkResult(EvidenceLinkView link, List<String> newlyUnlockedStageIds) {

    public EvidenceLinkResult {
        newlyUnlockedStageIds = newlyUnlockedStageIds == null ? List.of() : List.copyOf(newlyUnlockedStageIds);
    }
}
