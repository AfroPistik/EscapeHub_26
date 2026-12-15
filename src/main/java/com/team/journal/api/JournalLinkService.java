package com.team.journal.api;

import java.util.List;

/** Σημειώσεις και συσχετίσεις στοιχείων του ημερολογίου (E4-S3). */
public interface JournalLinkService {

    /**
     * Προσθέτει σημείωση. Αν δοθεί evidenceId, το στοιχείο πρέπει να είναι στο ημερολόγιο.
     *
     * @throws EvidenceNotRevealedException αν το στοιχείο δεν έχει αποκαλυφθεί
     */
    JournalNoteView addNote(long sessionId, String evidenceId, String content, long authorUserId);

    /** Οι σημειώσεις της session, ταξινομημένες κατά χρόνο προσθήκης. */
    List<JournalNoteView> listNotes(long sessionId);

    /**
     * Συνδέει δύο στοιχεία που υπάρχουν στο ημερολόγιο. Μετά τη σύνδεση εφαρμόζεται
     * {@code CombineEvidence} στο συνδεδεμένο σύνολο, ώστε οι συνδέσεις να μετράνε στους
     * κανόνες συνδυασμού (RequiresAll).
     *
     * @throws EvidenceNotRevealedException αν κάποιο στοιχείο δεν έχει αποκαλυφθεί
     */
    EvidenceLinkResult addLink(long sessionId, String firstEvidenceId, String secondEvidenceId,
                               String label, long createdByUserId);

    /** Οι συνδέσεις της session, ταξινομημένες κατά χρόνο προσθήκης. */
    List<EvidenceLinkView> listLinks(long sessionId);
}
