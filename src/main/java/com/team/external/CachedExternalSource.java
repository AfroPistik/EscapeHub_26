package com.team.external;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.Objects;

/**
 * Αποθηκεύει σε Caffeine cache τα επιτυχημένα {@link ExternalResult} ανά {@link ExternalQuery}
 * ώστε οι επαναλαμβανόμενες αναζητήσεις να μη ξανακαλούν την υποκείμενη πηγή.
 */
public final class CachedExternalSource implements ExternalSource {

    private final ExternalSource delegate;
    private final Cache<ExternalQuery, ExternalResult> cache;

    public CachedExternalSource(ExternalSource delegate, long maximumSize, Duration ttl) {
        this(delegate, maximumSize, ttl, Ticker.systemTicker());
    }

    public CachedExternalSource(ExternalSource delegate, long maximumSize, Duration ttl, Ticker ticker) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        if (maximumSize <= 0) {
            throw new IllegalArgumentException("maximumSize must be positive");
        }
        Objects.requireNonNull(ttl, "ttl");
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
        Objects.requireNonNull(ticker, "ticker");

        this.cache = Caffeine.newBuilder()
                .maximumSize(maximumSize)
                .expireAfterWrite(ttl)
                .ticker(ticker)
                .build();
    }

    @Override
    public String name() {
        return delegate.name();
    }

    @Override
    public ExternalResult lookup(ExternalQuery query) {
        Objects.requireNonNull(query, "query");
        ExternalResult existing = cache.getIfPresent(query);
        if (existing != null) {
            return existing;
        }
        ExternalResult fetched = delegate.lookup(query);
        if (fetched != null) {
            cache.put(query, fetched);
        }
        return fetched;
    }

    public long estimatedSize() {
        return cache.estimatedSize();
    }

    public void invalidateAll() {
        cache.invalidateAll();
    }
}