
package com.team.puzzle;

import com.team.common.error.ErrorCode;
import com.team.common.error.ErrorResponse;
import com.team.external.ExternalSourceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Πρέπει να προηγείται του GlobalExceptionHandler, που πιάνει Exception.class.
// Το μήνυμα της εξαίρεσης είναι για τα logs· ο παίκτης βλέπει μόνο ένα γενικό μήνυμα.


@Order(Ordered.HIGHEST_PRECEDENCE)
  
@RestControllerAdvice(basePackageClasses = LookupController.class)
class LookupExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(LookupExceptionHandler.class);

    @ExceptionHandler(ExternalSourceException.class)
  
    ResponseEntity<ErrorResponse> handleExternalSource(ExternalSourceException ex) {
        log.warn("External lookup failed ({}): {}", ex.kind(), ex.getMessage());
        return switch (ex.kind()) {
            case TIMEOUT -> error(HttpStatus.GATEWAY_TIMEOUT, ErrorCode.EXTERNAL_SOURCE_TIMEOUT,
                    "The external source did not answer in time");
            case RATE_LIMITED -> error(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.EXTERNAL_SOURCE_RATE_LIMITED,
                    "Too many requests to the external source, try again later");
            case UPSTREAM_ERROR, INVALID_RESPONSE -> error(HttpStatus.BAD_GATEWAY, ErrorCode.EXTERNAL_SOURCE_ERROR,
                    "The external source is not available");
            case UNKNOWN_SOURCE -> error(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Unknown external source");
        };
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, ErrorCode code, String message) {
        return ResponseEntity.status(status).body(ErrorResponse.of(code, message));
    }
}
