package com.team.journal.api;

import java.util.List;

public interface JournalService {

    /** Προσθέτει στοιχείο που έχει αποκαλυφθεί (E4-S1). Αλλιώς εξαίρεση. */
    JournalEntryView addEntry(long sessionId, String evidenceId, long addedByUserId);

    /** Όλες οι καταχωρήσεις της session, ταξινομημένες (E4-S2). */
    List<JournalEntryView> listEntries(long sessionId);
}