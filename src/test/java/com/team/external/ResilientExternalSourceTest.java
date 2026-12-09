package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.team.common.error.ErrorCode;
import com.team.common.error.ErrorResponse;
import com.team.common.error.GlobalExceptionHandler;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ResilientExternalSourceTest {

    private final GlobalExceptionHandler exceptionHandler = new GlobalExceptionHandler();

    private Retry fastRetry() {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ofMillis(10))
                .retryOnException(ex -> ex instanceof ExternalSourceException ese
                        && (ese.kind() == ExternalSourceException.Kind.TIMEOUT
                        || ese.kind() == ExternalSourceException.Kind.UPSTREAM_ERROR))
                .build();
        return Retry.of("test-retry", config);
    }

    private CircuitBreaker fastCircuitBreaker() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50.0f)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .recordException(ex -> ex instanceof ExternalSourceException ese
                        && (ese.kind() == ExternalSourceException.Kind.TIMEOUT
                        || ese.kind() == ExternalSourceException.Kind.UPSTREAM_ERROR
                        || ese.kind() == ExternalSourceException.Kind.RATE_LIMITED))
                .build();
        return CircuitBreaker.of("test-cb", config);
    }

    @Test
    void retriesOnTimeoutAndSucceeds() {
        AtomicInteger calls = new AtomicInteger();
        ExternalSource flakySource = new ExternalSource() {
            @Override
            public String name() {
                return "wikidata";
            }

            @Override
            public ExternalResult lookup(ExternalQuery query) {
                if (calls.incrementAndGet() < 3) {
                    throw new ExternalSourceException(ExternalSourceException.Kind.TIMEOUT, "Read timed out");
                }
                return ExternalResult.empty(name(), query, Instant.now());
            }
        };

        CircuitBreaker generousCb = CircuitBreaker.ofDefaults("test-cb-retry");
        ResilientExternalSource source = new ResilientExternalSource(flakySource, fastRetry(), generousCb);
        ExternalResult result = source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley"));

        assertNotNull(result);
        assertEquals(3, calls.get());
    }

    @Test
    void circuitBreakerOpensAfterRepeatedFailures() {
        AtomicInteger calls = new AtomicInteger();
        Retry noRetry = Retry.ofDefaults("no-retry");
        ExternalSource failingSource = new ExternalSource() {
            @Override
            public String name() {
                return "openlibrary";
            }

            @Override
            public ExternalResult lookup(ExternalQuery query) {
                calls.incrementAndGet();
                throw new ExternalSourceException(ExternalSourceException.Kind.UPSTREAM_ERROR, "HTTP 500 from upstream");
            }
        };

        ResilientExternalSource source = new ResilientExternalSource(failingSource, noRetry, fastCircuitBreaker());
        ExternalQuery query = new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein");

        assertThrows(ExternalSourceException.class, () -> source.lookup(query));
        assertThrows(ExternalSourceException.class, () -> source.lookup(query));

        // Now circuit breaker is OPEN -> next call fails fast without calling delegate
        ExternalSourceException openEx = assertThrows(ExternalSourceException.class, () -> source.lookup(query));
        assertEquals(ExternalSourceException.Kind.RATE_LIMITED, openEx.kind());
        assertEquals(2, calls.get());
    }

    @Test
    void doesNotRetryInvalidResponseForEmptyMalformedOrWrongSchemaJson() {
        String[] invalidPayloads = {
                "",
                "{\"title\": \"Incomplete JSON",
                "{\"unexpectedField\": 123}"
        };

        for (String payload : invalidPayloads) {
            AtomicInteger calls = new AtomicInteger();
            Retry retry = fastRetry();
            ExternalSource sourceWithBadPayload = new ExternalSource() {
                @Override
                public String name() {
                    return "openlibrary";
                }

                @Override
                public ExternalResult lookup(ExternalQuery query) {
                    calls.incrementAndGet();
                    throw new ExternalSourceException(
                            ExternalSourceException.Kind.INVALID_RESPONSE,
                            "Invalid JSON payload: " + payload);
                }
            };

            ResilientExternalSource resilient = new ResilientExternalSource(sourceWithBadPayload, retry, fastCircuitBreaker());
            ExternalSourceException ex = assertThrows(
                    ExternalSourceException.class,
                    () -> resilient.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Test")));

            assertEquals(ExternalSourceException.Kind.INVALID_RESPONSE, ex.kind());
            assertEquals(1, calls.get());
        }
    }

    @Test
    void mapsTimeoutTo503AndUpstreamOrInvalidJsonTo502() {
        ResponseEntity<ErrorResponse> timeoutResponse = exceptionHandler.handleExternalSource(
                new ExternalSourceException(ExternalSourceException.Kind.TIMEOUT, "Timeout"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, timeoutResponse.getStatusCode());
        assertNotNull(timeoutResponse.getBody());
        assertEquals(ErrorCode.EXTERNAL_SERVICE_UNAVAILABLE, timeoutResponse.getBody().code());

        ResponseEntity<ErrorResponse> upstream500Response = exceptionHandler.handleExternalSource(
                new ExternalSourceException(ExternalSourceException.Kind.UPSTREAM_ERROR, "500 Internal Server Error"));
        assertEquals(HttpStatus.BAD_GATEWAY, upstream500Response.getStatusCode());
        assertNotNull(upstream500Response.getBody());
        assertEquals(ErrorCode.EXTERNAL_BAD_GATEWAY, upstream500Response.getBody().code());

        ResponseEntity<ErrorResponse> invalidJsonResponse = exceptionHandler.handleExternalSource(
                new ExternalSourceException(ExternalSourceException.Kind.INVALID_RESPONSE, "Malformed or wrong schema JSON"));
        assertEquals(HttpStatus.BAD_GATEWAY, invalidJsonResponse.getStatusCode());
        assertNotNull(invalidJsonResponse.getBody());
        assertEquals(ErrorCode.EXTERNAL_BAD_GATEWAY, invalidJsonResponse.getBody().code());
    }
}