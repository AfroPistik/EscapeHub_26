package com.team.external;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import java.time.Duration;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Decorator που εφαρμόζει όριο συχνότητας (rate limit) σε ένα {@link ExternalSource}.
 *
 * <p>Το όριο είναι καθολικό ανά πηγή (όχι ανά χρήστη) και μοιράζεται σε όλα τα αιτήματα
 * που περνούν από αυτόν τον decorator.</p>
 */
public final class RateLimitedExternalSource implements ExternalSource {

    private static final Logger log = LoggerFactory.getLogger(RateLimitedExternalSource.class);

    private final ExternalSource delegate;
    private final RateLimiter rateLimiter;

    public RateLimitedExternalSource(
            ExternalSource delegate,
            int limitForPeriod,
            Duration refreshPeriod,
            Duration timeoutDuration) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        Objects.requireNonNull(refreshPeriod, "refreshPeriod must not be null");
        Objects.requireNonNull(timeoutDuration, "timeoutDuration must not be null");

        if (limitForPeriod <= 0) {
            throw new IllegalArgumentException("limitForPeriod must be greater than 0");
        }
        if (refreshPeriod.isZero() || refreshPeriod.isNegative()) {
            throw new IllegalArgumentException("refreshPeriod must be positive");
        }
        if (timeoutDuration.isNegative()) {
            throw new IllegalArgumentException("timeoutDuration must not be negative");
        }

        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(limitForPeriod)
                .limitRefreshPeriod(refreshPeriod)
                .timeoutDuration(timeoutDuration)
                .build();

        String limiterName = "external-source-" + delegate.name();
        this.rateLimiter = RateLimiter.of(limiterName, config);
    }

    public Duration refreshPeriod() {
        return rateLimiter.getRateLimiterConfig().getLimitRefreshPeriod();
    }

    public long retryAfterSeconds() {
        long seconds = refreshPeriod().toSeconds();
        return Math.max(1L, seconds);
    }

    @Override
    public String name() {
        return delegate.name();
    }

    @Override
    public ExternalResult lookup(ExternalQuery query) {
        Objects.requireNonNull(query, "query must not be null");
        try {
            return RateLimiter.decorateCheckedSupplier(rateLimiter, () -> delegate.lookup(query)).get();
        } catch (RequestNotPermitted ex) {
            log.warn(
                    "Rate limit exceeded for source '{}' (limit={}/{}s)",
                    delegate.name(),
                    rateLimiter.getRateLimiterConfig().getLimitForPeriod(),
                    rateLimiter.getRateLimiterConfig().getLimitRefreshPeriod().toSeconds());
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.RATE_LIMITED,
                    "Rate limit exceeded for source '" + delegate.name() + "'");
        } catch (ExternalSourceException ex) {
            throw ex;
        } catch (Throwable ex) {
            throw new ExternalSourceException(
                    ExternalSourceException.Kind.UPSTREAM_ERROR,
                    "Unexpected error in external source '" + delegate.name() + "'",
                    ex);
        }
    }
}
