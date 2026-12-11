package com.team.journal.internal;

import com.team.journal.api.EvidenceNotRevealedException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Πρέπει να προηγείται του GlobalExceptionHandler, που πιάνει Exception.class.
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackageClasses = JournalController.class)
class JournalExceptionHandler {

    @ExceptionHandler(EvidenceNotRevealedException.class)
    ProblemDetail handleNotRevealed(EvidenceNotRevealedException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
    }
}