package com.team.mission.session;

import com.team.common.error.ErrorCode;
import com.team.common.error.ErrorResponse;
import com.team.common.error.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class OptimisticLockConflictResponseTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void optimisticLockFailure_isMappedTo409Conflict() {
        ResponseEntity<ErrorResponse> response =
                handler.handleOptimisticLock(new OptimisticLockingFailureException("stale version"));

        assertEquals(409, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(ErrorCode.CONFLICT, response.getBody().code());
    }
}