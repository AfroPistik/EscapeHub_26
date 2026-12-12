package com.team.journal.internal;

import com.team.common.error.ErrorCode;
import com.team.common.error.ErrorResponse;
import com.team.journal.api.EvidenceNotRevealedException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Πρέπει να προηγείται του GlobalExceptionHandler, που πιάνει Exception.class.
// Επιστρέφει το κοινό ErrorResponse ώστε το frontend να έχει ένα μόνο format σφαλμάτων.
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackageClasses = JournalController.class)
class JournalExceptionHandler {

    @ExceptionHandler(EvidenceNotRevealedException.class)
    ResponseEntity<ErrorResponse> handleNotRevealed(EvidenceNotRevealedException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                .body(ErrorResponse.of(ErrorCode.EVIDENCE_NOT_REVEALED, ex.getMessage()));
    }
}