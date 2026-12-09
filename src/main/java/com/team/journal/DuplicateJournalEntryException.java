package com.team.journal;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Το στοιχείο υπάρχει ήδη στο ημερολόγιο της session → 409. */
public class DuplicateJournalEntryException extends ResponseStatusException {
    public DuplicateJournalEntryException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
