package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ResilientExternalSourceTest {

    private Retry noRetry() {
        return Retry.of("no-retry", RetryConfig.custom().maxAttempts(1).build());
    }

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
                        || ese.kind() == ExternalSourceException.Kind.UPSTREAM_ERROR))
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
        assertEquals(CircuitBreaker.State.CLOSED, generousCb.getState());
    }

    @Test
    void circuitBreakerOpensAfterRepeatedFailures() {
        AtomicInteger calls = new AtomicInteger();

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

        ResilientExternalSource source = new ResilientExternalSource(failingSource, noRetry(), fastCircuitBreaker());
        ExternalQuery query = new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein");

        assertThrows(ExternalSourceException.class, () -> source.lookup(query));
        assertThrows(ExternalSourceException.class, () -> source.lookup(query));

        // Now circuit breaker is OPEN -> next call fails fast without calling delegate
        ExternalSourceException openEx = assertThrows(ExternalSourceException.class, () -> source.lookup(query));
        assertEquals(ExternalSourceException.Kind.CIRCUIT_OPEN, openEx.kind());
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
    void rateLimitedAndRejectedAreNotRetriedAndDoNotOpenTheCircuit() {
        for (ExternalSourceException.Kind kind : new ExternalSourceException.Kind[] {
                ExternalSourceException.Kind.RATE_LIMITED, ExternalSourceException.Kind.UPSTREAM_REJECTED}) {
            AtomicInteger calls = new AtomicInteger();
            ExternalSource source = new ExternalSource() {
                @Override
                public String name() {
                    return "openlibrary";
                }

                @Override
                public ExternalResult lookup(ExternalQuery query) {
                    calls.incrementAndGet();
                    throw new ExternalSourceException(kind, "rejected");
                }
            };
            CircuitBreaker cb = fastCircuitBreaker();
            ResilientExternalSource resilient = new ResilientExternalSource(source, fastRetry(), cb);
            ExternalQuery query = new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein");

            for (int i = 0; i < 5; i++) {
                ExternalSourceException ex = assertThrows(ExternalSourceException.class, () -> resilient.lookup(query));
                assertEquals(kind, ex.kind());
            }
            assertEquals(5, calls.get(), "no retries, no fail-fast");
            assertEquals(CircuitBreaker.State.CLOSED, cb.getState());
        }
    }

    @Test
    void circuitClosesAgainAfterSuccessInHalfOpenState() {
        AtomicBoolean healthy = new AtomicBoolean(false);
        ExternalSource source = new ExternalSource() {
            @Override
            public String name() {
                return "openlibrary";
            }

            @Override
            public ExternalResult lookup(ExternalQuery query) {
                if (!healthy.get()) {
                    throw new ExternalSourceException(ExternalSourceException.Kind.UPSTREAM_ERROR, "HTTP 500");
                }
                return ExternalResult.empty(name(), query, Instant.now());
            }
        };
        CircuitBreaker cb = CircuitBreaker.of("half-open-cb", CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50.0f)
                .permittedNumberOfCallsInHalfOpenState(1)
                .build());
        ResilientExternalSource resilient = new ResilientExternalSource(source, noRetry(), cb);
        ExternalQuery query = new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein");

        assertThrows(ExternalSourceException.class, () -> resilient.lookup(query));
        assertThrows(ExternalSourceException.class, () -> resilient.lookup(query));
        assertEquals(CircuitBreaker.State.OPEN, cb.getState());

        cb.transitionToHalfOpenState();
        healthy.set(true);
        assertNotNull(resilient.lookup(query));
        assertEquals(CircuitBreaker.State.CLOSED, cb.getState());
    }

    @Test
    void defaultConfigurationIsAppliedAndDoesNotRetryClientErrors() {
        assertEquals(2, ResilientExternalSource.defaultRetry("x").getRetryConfig().getMaxAttempts());
        CircuitBreakerConfig cbConfig = ResilientExternalSource.defaultCircuitBreaker("x").getCircuitBreakerConfig();
        assertEquals(10, cbConfig.getSlidingWindowSize());
        assertEquals(5, cbConfig.getMinimumNumberOfCalls());
        assertEquals(50.0f, cbConfig.getFailureRateThreshold());

        AtomicInteger calls = new AtomicInteger();
        ExternalSource rejecting = new ExternalSource() {
            @Override
            public String name() {
                return "wikidata";
            }

            @Override
            public ExternalResult lookup(ExternalQuery query) {
                calls.incrementAndGet();
                throw new ExternalSourceException(ExternalSourceException.Kind.UPSTREAM_REJECTED, "HTTP 404");
            }
        };
        ResilientExternalSource resilient = new ResilientExternalSource(rejecting);
        assertThrows(ExternalSourceException.class,
                () -> resilient.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Nobody")));
        assertEquals(1, calls.get());
    }

}