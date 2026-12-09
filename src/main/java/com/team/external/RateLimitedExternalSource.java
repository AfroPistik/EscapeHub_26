package com.team.external;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import java.time.Duration;
import java.util.Objects;

/**
 * Περιορίζει τις κλήσεις προς ένα {@link ExternalSource} με Resilience4j {@link RateLimiter}.
 * Όταν ξεπεραστεί το όριο, πετά {@link ExternalSourceException} με {@link ExternalSourceException.Kind#RATE_LIMITED}
 * και φιλικό μήνυμα χωρίς τεχνικές λεπτομέρειες.
 */
public final class RateLimitedExternalSource implements ExternalSource {

    public static final String FRIENDLY_RATE_LIMIT_MESSAGE =
            "Πολλά αιτήματα σε σύντομο χρονικό διάστημα. Περίμενε λίγο και δοκίμασε ξανά.";

    private final ExternalSource delegate;
    private final RateLimiter rateLimiter;

    public RateLimitedExternalSource(ExternalSource delegate, int maxRequestsPerPeriod, Duration refreshPeriod) {
        this(delegate, createRateLimiter(delegate, maxRequestsPerPeriod, refreshPeriod));
    }

    public RateLimitedExternalSource(ExternalSource delegate, RateLimiter rateLimiter) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.rateLimiter = Objects.requireNonNull(rateLimiter, "rateLimiter");
    }

    private static RateLimiter createRateLimiter(
            ExternalSource delegate,
            int maxRequestsPerPeriod,
            Duration refreshPeriod) {
        Objects.requireNonNull(delegate, "delegate");
        if (maxRequestsPerPeriod <= 0) {
            throw new IllegalArgumentException("maxRequestsPerPeriod must be positive");
        }
        Objects.requireNonNull(refreshPeriod, "refreshPeriod");
        if (refreshPeriod.isZero() || refreshPeriod.isNegative()) {
            throw new IllegalArgumentException("refreshPeriod must be positive");
        }

        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(maxRequestsPerPeriod)
                .limitRefreshPeriod(refreshPeriod)
                .timeoutDuration(Duration.ZERO)
                .build();
        return RateLimiter.of("external-" + delegate.name(), config);
    }

    @Override
    public String name() {
        return delegate.name();
    }

    @Override
    public ExternalResult lookup(ExternalQuery query) {
        Objects.requireNonNull(query, "query");
        boolean permitted = rateLimiter.acquirePermission();
        if (!permitted) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.RATE_LIMITED,
                    FRIENDLY_RATE_LIMIT_MESSAGE
            );
        }
        return delegate.lookup(query);
    }
}
