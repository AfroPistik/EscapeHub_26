package com.team.journal;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Το στοιχείο δεν έχει αποκαλυφθεί στη session (E4-S1) → 403. */
public class ForbiddenEvidenceException extends ResponseStatusException {
    public ForbiddenEvidenceException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
