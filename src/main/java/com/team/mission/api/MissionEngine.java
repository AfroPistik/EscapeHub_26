package com.team.mission.api;

import com.team.mission.model.MissionDefinition;

/**
 * Καθαρή λογική αποστολής, χωρίς βάση και χωρίς εσωτερική κατάσταση.
 * Ο ορισμός της αποστολής δίνεται σε κάθε κλήση, ώστε η ίδια μηχανή να εξυπηρετεί
 * πολλές ομάδες και αποστολές και να συνεχίζει σωστά μετά από επανεκκίνηση.
 */
public interface MissionEngine {

    /** Η αρχική κατάσταση μιας αποστολής, όπως ορίζεται από τον ορισμό της. */
    MissionState initialState(MissionDefinition definition);

    /** Επιστρέφει νέα κατάσταση ({@link Applied}) ή σφάλμα με κωδικό ({@link Rejected}). */
    ApplyResult apply(MissionDefinition definition, MissionState state, Action action);

    /**
     * Κεντρικός έλεγχος προϋποθέσεων (E10-S1). Δεν ελέγχει την ορθότητα απάντησης,
     * ώστε να μη διαρρέει η λύση.
     */
    boolean canPerform(MissionDefinition definition, MissionState state, Action action);
}