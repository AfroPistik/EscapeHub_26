package com.team.journal.api;

/** Το «Rejected» του ημερολογίου: το στοιχείο δεν έχει αποκαλυφθεί στη session. */
public class EvidenceNotRevealedException extends RuntimeException {

    private final long sessionId;
    private final String evidenceId;

    public EvidenceNotRevealedException(long sessionId, String evidenceId) {
        super("Το στοιχείο '" + evidenceId + "' δεν έχει αποκαλυφθεί στη session " + sessionId);
        this.sessionId = sessionId;
        this.evidenceId = evidenceId;
    }

    public long getSessionId() {
        return sessionId;
    }

    public String getEvidenceId() {
        return evidenceId;
    }
}