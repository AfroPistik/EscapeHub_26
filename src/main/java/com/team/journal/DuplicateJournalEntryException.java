package com.team.journal;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Προαιρετικό: το στοιχείο υπάρχει ήδη στο ημερολόγιο. */
@ResponseStatus(HttpStatus.CONFLICT)
public class DuplicateJournalEntryException extends RuntimeException {
    public DuplicateJournalEntryException(String message) {
        super(message);
    }
}