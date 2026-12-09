package com.team.journal;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Το στοιχείο δεν έχει αποκαλυφθεί στη session (E4-S1). */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class ForbiddenEvidenceException extends RuntimeException {
    public ForbiddenEvidenceException(String message) {
        super(message);
    }
}