package com.team.mission.catalog;

import java.util.List;
import java.util.Optional;

/**
 * Πηγή των διαθέσιμων αποστολών.
 * Όποιος τη χρησιμοποιεί δεν χρειάζεται να ξέρει από πού έρχονται οι αποστολές
 * (π.χ. αρχεία JSON).
 */
public interface MissionCatalog {

    /** Όλες οι διαθέσιμες αποστολές. Κενή λίστα αν δεν υπάρχει καμία. */
    List<MissionSummary> findAll();

    /** Η αποστολή με αυτό το id, ή κενό αν δεν υπάρχει. */
    Optional<MissionSummary> findById(String id);

    /** Αν υπάρχει αποστολή με αυτό το id. */
    default boolean exists(String id) {
        return findById(id).isPresent();
    }
}