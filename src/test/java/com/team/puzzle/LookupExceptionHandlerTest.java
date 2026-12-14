
package com.team.puzzle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.team.common.error.ErrorCode;
import com.team.common.error.ErrorResponse;
import com.team.external.ExternalSourceException;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;


class LookupExceptionHandlerTest {

    private static final String INTERNAL_DETAIL = "secret internal detail";

    private final LookupExceptionHandler handler = new LookupExceptionHandler();

    private ResponseEntity<ErrorResponse> handle(ExternalSourceException.Kind kind) {
        return handler.handleExternalSource(new ExternalSourceException(kind, INTERNAL_DETAIL));
    }

    @Test
  
    void timeoutGives504() {
        ResponseEntity<ErrorResponse> response = handle(ExternalSourceException.Kind.TIMEOUT);

        assertEquals(504, response.getStatusCode().value());
        assertEquals(ErrorCode.EXTERNAL_SOURCE_TIMEOUT, response.getBody().code());
    }

    @Test
  
    void rateLimitGives429() {
        ResponseEntity<ErrorResponse> response = handle(ExternalSourceException.Kind.RATE_LIMITED);

        assertEquals(429, response.getStatusCode().value());
        assertEquals(ErrorCode.EXTERNAL_SOURCE_RATE_LIMITED, response.getBody().code());
    }

    @Test
  
    void upstreamErrorAndInvalidResponseGive502() {
        for (ExternalSourceException.Kind kind : new ExternalSourceException.Kind[] {
                ExternalSourceException.Kind.UPSTREAM_ERROR, ExternalSourceException.Kind.INVALID_RESPONSE}) {
            ResponseEntity<ErrorResponse> response = handle(kind);

            assertEquals(502, response.getStatusCode().value());
            assertEquals(ErrorCode.EXTERNAL_SOURCE_ERROR, response.getBody().code());
        }
    }

    @Test
  
    void unknownSourceGives400() {
        ResponseEntity<ErrorResponse> response = handle(ExternalSourceException.Kind.UNKNOWN_SOURCE);

        assertEquals(400, response.getStatusCode().value());
        assertEquals(ErrorCode.VALIDATION_ERROR, response.getBody().code());
    }

    @Test
  
    void playerNeverSeesTheInternalMessage() {
        for (ExternalSourceException.Kind kind : ExternalSourceException.Kind.values()) {
            assertFalse(handle(kind).getBody().message().contains(INTERNAL_DETAIL));
        }
    }
}
