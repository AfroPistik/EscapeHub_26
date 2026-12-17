package com.team.common.error;

import com.team.external.ExternalSourceException;
import com.team.external.ExternalSourceMessages;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NotFoundException e) {
        return build(HttpStatus.NOT_FOUND, e);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(ConflictException e) {
        return build(HttpStatus.CONFLICT, e);
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleForbidden(ForbiddenException e) {
        return build(HttpStatus.FORBIDDEN, e);
    }


    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleOptimisticLock(OptimisticLockingFailureException e) {
        // Δύο ταυτόχρονες γραφές στην ίδια εγγραφή (@Version): η δεύτερη χάνει και ξαναδοκιμάζει.
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of(ErrorCode.CONFLICT, "The resource was modified by another request, please retry"));
    }


    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ErrorResponse> handleValidation(ValidationException e) {
        return build(HttpStatus.BAD_REQUEST, e);
    }
@ExceptionHandler(ExternalSourceException.class)
public ResponseEntity<ErrorResponse> handleExternalSource(ExternalSourceException e) {
    String friendlyMessage = ExternalSourceMessages.friendlyMessage(e.kind());

    if (e.kind() == ExternalSourceException.Kind.UNKNOWN_SOURCE) {
        log.error("External source configuration error: {}", e.getMessage(), e);
    } else {
        log.warn("External source error [{}]: {}", e.kind(), e.getMessage());
    }

    return switch (e.kind()) {
        case RATE_LIMITED -> ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ErrorResponse.of(ErrorCode.RATE_LIMIT_EXCEEDED, friendlyMessage));

        case TIMEOUT, CIRCUIT_OPEN ->
                ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body(ErrorResponse.of(
                                ErrorCode.EXTERNAL_SERVICE_UNAVAILABLE, friendlyMessage));

        case UPSTREAM_ERROR, UPSTREAM_REJECTED, INVALID_RESPONSE ->
                ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                        .body(ErrorResponse.of(
                                ErrorCode.EXTERNAL_BAD_GATEWAY, friendlyMessage));

        case UNKNOWN_SOURCE ->
                ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(ErrorResponse.of(
                                ErrorCode.INTERNAL_SERVER_ERROR, friendlyMessage));
    };
}

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleBeanValidation(MethodArgumentNotValidException e) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError fe : e.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(fe.getField(), Objects.toString(fe.getDefaultMessage(), "invalid"));
        }
        return ResponseEntity.badRequest()
                .body(ErrorResponse.withFields(ErrorCode.VALIDATION_ERROR, "Validation failed", fields));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of(ErrorCode.VALIDATION_ERROR, "Malformed or missing request body"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of(ErrorCode.VALIDATION_ERROR, "Invalid value for parameter '" + e.getName() + "'"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        // Spring's own 4xx errors (405, 415, unknown URL...) keep their status
        if (e instanceof org.springframework.web.ErrorResponse springError
                && springError.getStatusCode().is4xxClientError()) {
            int status = springError.getStatusCode().value();
            return ResponseEntity.status(status)
                    .headers(springError.getHeaders())
                    .body(ErrorResponse.of(codeFor(status), "Request failed"));
        }
        log.error("Unexpected error", e); // stack trace stays in the log only
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of(ErrorCode.INTERNAL_SERVER_ERROR, "Unexpected error"));
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, ApiException e) {
        return ResponseEntity.status(status).body(ErrorResponse.of(e.getCode(), e.getMessage()));
    }

    private static ErrorCode codeFor(int status) {
        return switch (status) {
            case 401 -> ErrorCode.UNAUTHORIZED;
            case 403 -> ErrorCode.FORBIDDEN;
            case 404 -> ErrorCode.NOT_FOUND;
            case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
            case 409 -> ErrorCode.CONFLICT;
            default -> ErrorCode.VALIDATION_ERROR;
        };
    }
}