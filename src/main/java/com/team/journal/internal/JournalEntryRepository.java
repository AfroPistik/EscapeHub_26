package com.team.journal.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {

    /**
     * Ταξινόμηση κατά χρόνο προσθήκης· το id σπάει την ισοβαθμία ντετερμινιστικά.
     * TODO: pagination όταν μεγαλώσουν τα ημερολόγια (προς το παρόν επιστρέφονται όλα).
     */
    List<JournalEntry> findBySessionIdOrderByCreatedAtAscIdAsc(long sessionId);

    boolean existsBySessionIdAndEvidenceId(long sessionId, String evidenceId);
}