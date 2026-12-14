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
 * Διακοσμητής (decorator) {@link ExternalSource} με μηχανισμούς {@link Retry} και
 * {@link CircuitBreaker} από το Resilience4j.
 *
 * <p>Προτεινόμενη σειρά σύνθεσης decorators: {@code Cached(Resilient(RateLimited(raw)))},
 * ώστε οι επαναλήψεις να σέβονται το όριο κλήσεων και να μην επιβαρύνουν το upstream όταν
 * το κύκλωμα είναι ανοιχτό.
 *
 * <p>Προεπιλεγμένες ρυθμίσεις:
 * <ul>
 *   <li>Retry: έως 3 προσπάθειες με exponential backoff και jitter (αρχική αναμονή 200ms),
 *       μόνο για {@link ExternalSourceException.Kind#TIMEOUT} και
 *       {@link ExternalSourceException.Kind#UPSTREAM_ERROR}.</li>
 *   <li>CircuitBreaker: παράθυρο 10 κλήσεων, ελάχιστες 5 κλήσεις, όριο αστοχίας 50%,
 *       αναμονή 10s σε κατάσταση OPEN, καταγράφοντας μόνο {@code TIMEOUT} και
 *       {@code UPSTREAM_ERROR}.</li>
 * </ul>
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
        IntervalFunction backoffWithJitter = IntervalFunction.ofExponentialRandomBackoff(
                Duration.ofMillis(200),
                2.0,
                0.5,
                Duration.ofSeconds(2));
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(3)
                .intervalFunction(backoffWithJitter)
                .retryOnException(ResilientExternalSource::isRetryable)
                .build();
        return Retry.of("external-retry-" + name, config);
    }

    public static CircuitBreaker defaultCircuitBreaker(String name) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50.0f)
                .waitDurationInOpenState(Duration.ofSeconds(10))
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
        Supplier<ExternalResult> withCircuit = CircuitBreaker.decorateSupplier(circuitBreaker, call);
        Supplier<ExternalResult> withRetryAndCircuit = Retry.decorateSupplier(retry, withCircuit);

        try {
            return withRetryAndCircuit.get();
        } catch (CallNotPermittedException e) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.CIRCUIT_OPEN,
                    "Circuit breaker open for source '" + delegate.name() + "'",
                    e);
        }
    }
}