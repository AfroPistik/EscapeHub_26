package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ResilientExternalSourceTest {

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

    private Retry singleAttemptRetry(String name) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(1)
                .build();
        return Retry.of(name, config);
    }

    private CircuitBreaker fastCircuitBreaker(Duration openWait) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50.0f)
                .permittedNumberOfCallsInHalfOpenState(1)
                .waitDurationInOpenState(openWait)
                .recordException(ex -> ex instanceof ExternalSourceException ese
                        && (ese.kind() == ExternalSourceException.Kind.TIMEOUT
                        || ese.kind() == ExternalSourceException.Kind.UPSTREAM_ERROR))
                .build();
        return CircuitBreaker.of("test-cb", config);
    }

    @Test
    void retriesOnTimeoutAndSucceedsWhileKeepingCircuitClosed() {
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

        CircuitBreaker cb = CircuitBreaker.ofDefaults("test-cb-closed");
        ResilientExternalSource source = new ResilientExternalSource(flakySource, fastRetry(), cb);
        ExternalResult result = source.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley"));

        assertNotNull(result);
        assertEquals(3, calls.get());
        assertEquals(CircuitBreaker.State.CLOSED, cb.getState());
    }

    @Test
    void circuitBreakerOpensAndTransitionsHalfOpenToClosed() {
        AtomicInteger calls = new AtomicInteger();
        Retry noRetry = singleAttemptRetry("no-retry-cb");
        ExternalSource sourceDelegate = new ExternalSource() {
            @Override
            public String name() {
                return "openlibrary";
            }

            @Override
            public ExternalResult lookup(ExternalQuery query) {
                int attempt = calls.incrementAndGet();
                if (attempt <= 2) {
                    throw new ExternalSourceException(ExternalSourceException.Kind.UPSTREAM_ERROR, "HTTP 500");
                }
                return ExternalResult.empty(name(), query, Instant.now());
            }
        };

        CircuitBreaker cb = fastCircuitBreaker(Duration.ofSeconds(30));
        ResilientExternalSource source = new ResilientExternalSource(sourceDelegate, noRetry, cb);
        ExternalQuery query = new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein");

        assertThrows(ExternalSourceException.class, () -> source.lookup(query));
        assertThrows(ExternalSourceException.class, () -> source.lookup(query));
        assertEquals(CircuitBreaker.State.OPEN, cb.getState());

        // OPEN state rejects immediately with CIRCUIT_OPEN without calling delegate
        ExternalSourceException openEx = assertThrows(ExternalSourceException.class, () -> source.lookup(query));
        assertEquals(ExternalSourceException.Kind.CIRCUIT_OPEN, openEx.kind());
        assertEquals(2, calls.get());

        // Transition to HALF_OPEN and succeed -> closes circuit
        cb.transitionToHalfOpenState();
        assertEquals(CircuitBreaker.State.HALF_OPEN, cb.getState());

        ExternalResult recovered = source.lookup(query);
        assertNotNull(recovered);
        assertEquals(3, calls.get());
        assertEquals(CircuitBreaker.State.CLOSED, cb.getState());
    }

    @Test
    void doesNotRetryInvalidResponseRateLimitedOrClientError() {
        ExternalSourceException.Kind[] nonRetriedKinds = {
                ExternalSourceException.Kind.INVALID_RESPONSE,
                ExternalSourceException.Kind.RATE_LIMITED,
                ExternalSourceException.Kind.CLIENT_ERROR
        };

        for (ExternalSourceException.Kind kind : nonRetriedKinds) {
            AtomicInteger calls = new AtomicInteger();
            ExternalSource sourceWithError = new ExternalSource() {
                @Override
                public String name() {
                    return "openlibrary";
                }

                @Override
                public ExternalResult lookup(ExternalQuery query) {
                    calls.incrementAndGet();
                    throw new ExternalSourceException(kind, "Error kind " + kind);
                }
            };

            CircuitBreaker cb = fastCircuitBreaker(Duration.ofSeconds(30));
            ResilientExternalSource resilient = new ResilientExternalSource(sourceWithError, fastRetry(), cb);
            ExternalSourceException ex = assertThrows(
                    ExternalSourceException.class,
                    () -> resilient.lookup(new ExternalQuery(ExternalQueryType.BOOK, "Test")));

            assertEquals(kind, ex.kind());
            assertEquals(1, calls.get());
            assertEquals(CircuitBreaker.State.CLOSED, cb.getState());
        }
    }

    @Test
    void rateLimitedInnerDecoratorDoesNotOpenResilientCircuitBreaker() {
        AtomicInteger calls = new AtomicInteger();
        ExternalSource rateLimitedInner = new ExternalSource() {
            @Override
            public String name() {
                return "wikidata";
            }

            @Override
            public ExternalResult lookup(ExternalQuery query) {
                calls.incrementAndGet();
                throw new ExternalSourceException(ExternalSourceException.Kind.RATE_LIMITED, "Local rate limit");
            }
        };

        CircuitBreaker cb = fastCircuitBreaker(Duration.ofSeconds(30));
        ResilientExternalSource resilientOverRateLimit =
                new ResilientExternalSource(rateLimitedInner, singleAttemptRetry("no-retry-rl"), cb);
        ExternalQuery query = new ExternalQuery(ExternalQueryType.PERSON, "Ada Lovelace");

        for (int i = 0; i < 3; i++) {
            ExternalSourceException ex = assertThrows(ExternalSourceException.class, () -> resilientOverRateLimit.lookup(query));
            assertEquals(ExternalSourceException.Kind.RATE_LIMITED, ex.kind());
        }

        assertEquals(3, calls.get());
        assertEquals(CircuitBreaker.State.CLOSED, cb.getState());
    }

    @Test
    void defaultConfigsAreInitializedWithExpectedNames() {
        ExternalSource dummy = new ExternalSource() {
            @Override
            public String name() {
                return "sample";
            }

            @Override
            public ExternalResult lookup(ExternalQuery query) {
                return ExternalResult.empty(name(), query, Instant.now());
            }
        };

        Retry retry = ResilientExternalSource.defaultRetry(dummy.name());
        CircuitBreaker cb = ResilientExternalSource.defaultCircuitBreaker(dummy.name());

        assertEquals("external-retry-sample", retry.getName());
        assertEquals(3, retry.getRetryConfig().getMaxAttempts());
        assertEquals("external-cb-sample", cb.getName());
        assertEquals(5, cb.getCircuitBreakerConfig().getMinimumNumberOfCalls());
        assertEquals(10, cb.getCircuitBreakerConfig().getSlidingWindowSize());
    }
}