package com.team.external;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.time.Duration;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Προσθέτει ανθεκτικότητα (retry και circuit breaker) γύρω από μια εξωτερική πηγή (E5-S5).
 *
 * <p>Σειρά (από έξω προς τα μέσα): circuit breaker → retry → πηγή. Ένα αίτημα μετράει μία φορά
 * στο κύκλωμα ακόμα κι αν ξαναδοκιμαστεί. Όταν το κύκλωμα είναι ανοιχτό, η κλήση αποτυγχάνει
 * αμέσως με {@code CIRCUIT_OPEN}, χωρίς να φτάσει στην πηγή.
 *
 * <p>Retry (εκθετική αναμονή με jitter) γίνεται μόνο για {@code TIMEOUT} και {@code UPSTREAM_ERROR}.
 * Δεν γίνεται σε {@code RATE_LIMITED}, {@code UPSTREAM_REJECTED} (4xx) και {@code INVALID_RESPONSE}.
 * Στο κύκλωμα μετράνε μόνο τα {@code TIMEOUT} και {@code UPSTREAM_ERROR}.
 *
 * <p>Προτεινόμενη σύνθεση με το όριο κλήσεων: Cached(Resilient(RateLimited(πηγή))). Έτσι κάθε
 * retry καταναλώνει permit και το ανοιχτό κύκλωμα δεν καταναλώνει.
 */
public final class ResilientExternalSource implements ExternalSource {

    private final ExternalSource delegate;
    private final Retry retry;
    private final CircuitBreaker circuitBreaker;

    public ResilientExternalSource(ExternalSource delegate) {
        this(delegate, defaultRetry(delegate.name()), defaultCircuitBreaker(delegate.name()));
    }

    public ResilientExternalSource(ExternalSource delegate, Retry retry, CircuitBreaker circuitBreaker) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.retry = Objects.requireNonNull(retry, "retry");
        this.circuitBreaker = Objects.requireNonNull(circuitBreaker, "circuitBreaker");
    }

    public static Retry defaultRetry(String name) {
        return retryOf(name, 2, Duration.ofMillis(200));
    }

    public static Retry retryOf(String name, int maxAttempts, Duration initialWait) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(maxAttempts)
                .intervalFunction(IntervalFunction.ofExponentialRandomBackoff(initialWait, 2.0, 0.5))
                .retryOnException(ResilientExternalSource::isRetryable)
                .build();
        return Retry.of("external-retry-" + name, config);
    }

    public static CircuitBreaker defaultCircuitBreaker(String name) {
        return circuitBreakerOf(name, 10, 5, 50.0f, Duration.ofSeconds(10));
    }

    public static CircuitBreaker circuitBreakerOf(String name, int slidingWindowSize,
                                                  int minimumNumberOfCalls, float failureRateThreshold, Duration openStateWait) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowSize(slidingWindowSize)
                .minimumNumberOfCalls(minimumNumberOfCalls)
                .failureRateThreshold(failureRateThreshold)
                .waitDurationInOpenState(openStateWait)
                .recordException(ResilientExternalSource::isCircuitFailure)
                .build();
        return CircuitBreaker.of("external-cb-" + name, config);
    }

    private static boolean isRetryable(Throwable ex) {
        if (ex instanceof CallNotPermittedException) {
            return false;
        }
        if (ex instanceof ExternalSourceException ese) {
            return ese.kind() == ExternalSourceException.Kind.TIMEOUT
                    || ese.kind() == ExternalSourceException.Kind.UPSTREAM_ERROR;
        }
        return false;
    }

    private static boolean isCircuitFailure(Throwable ex) {
        if (ex instanceof ExternalSourceException ese) {
            return ese.kind() == ExternalSourceException.Kind.TIMEOUT
                    || ese.kind() == ExternalSourceException.Kind.UPSTREAM_ERROR;
        }
        return false;
    }

    @Override
    public String name() {
        return delegate.name();
    }

    @Override
    public ExternalResult lookup(ExternalQuery query) {
        Objects.requireNonNull(query, "query");
        Supplier<ExternalResult> call = () -> delegate.lookup(query);
                Supplier<ExternalResult> withRetry = Retry.decorateSupplier(retry, call);
                Supplier<ExternalResult> withCircuit = CircuitBreaker.decorateSupplier(circuitBreaker, withRetry);

        try {
            return withCircuit.get();
        } catch (CallNotPermittedException e) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.CIRCUIT_OPEN,
                    "Circuit breaker open for source '" + delegate.name() + "'",
                    e);
        }
    }
}