package com.team.journal.internal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface JournalEntryRepository extends JpaRepository<JournalEntry, Long> {

    /** Ταξινόμηση κατά χρόνο προσθήκης· το id σπάει την ισοβαθμία ντετερμινιστικά. */
    List<JournalEntry> findBySessionIdOrderByCreatedAtAscIdAsc(long sessionId);
}