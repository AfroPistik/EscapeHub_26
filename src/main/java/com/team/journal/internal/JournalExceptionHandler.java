package com.team.journal.internal;

import com.team.journal.api.EvidenceNotRevealedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackageClasses = JournalController.class)
class JournalExceptionHandler {

    @ExceptionHandler(EvidenceNotRevealedException.class)
    ProblemDetail handleNotRevealed(EvidenceNotRevealedException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
    }
}