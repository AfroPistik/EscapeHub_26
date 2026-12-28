package com.team.journal.internal;

import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Ξαναδοκιμάζει μια ενέργεια όταν δύο αιτήματα γράφουν ταυτόχρονα την ίδια εγγραφή (@Version).
 * Πρέπει να τυλίγει ΟΛΟΚΛΗΡΟ το transaction και όχι να καλείται μέσα του. Μόνο το
 * {@link OptimisticLockingFailureException} ξαναδοκιμάζεται· όλα τα υπόλοιπα σφάλματα περνούν αμέσως.
 * Αν εξαντληθούν οι προσπάθειες, πετάγεται η τελευταία εξαίρεση (το GlobalExceptionHandler τη στέλνει ως 409).
 */
final class OptimisticRetry {

    static final int DEFAULT_ATTEMPTS = 5;
    static final Duration DEFAULT_WAIT = Duration.ofMillis(20);

    private final Retry retry;

    OptimisticRetry() {
        this(DEFAULT_ATTEMPTS, DEFAULT_WAIT);
    }

    OptimisticRetry(int maxAttempts, Duration initialWait) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(maxAttempts)
                .intervalFunction(IntervalFunction.ofExponentialRandomBackoff(initialWait, 2.0, 0.5))
                .retryOnException(e -> e instanceof OptimisticLockingFailureException)
                .build();
        this.retry = Retry.of("journal-optimistic-lock", config);
    }

    <T> T execute(Supplier<T> action) {
        return Retry.decorateSupplier(retry, action).get();
    }
}