package com.team.external;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

/**
 * Decorator που αποθηκεύει σε Caffeine cache τα αποτελέσματα ενός {@link ExternalSource}.
 */
public final class CachedExternalSource implements ExternalSource {

    private final ExternalSource delegate;
    private final Cache<CacheKey, ExternalResult> cache;

    public CachedExternalSource(
            ExternalSource delegate,
            long maximumSize,
            Duration ttl) {
        this(delegate, maximumSize, ttl, Ticker.systemTicker());
    }

    public CachedExternalSource(
            ExternalSource delegate,
            long maximumSize,
            Duration ttl,
            Ticker ticker) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
        Objects.requireNonNull(ttl, "ttl must not be null");
        Objects.requireNonNull(ticker, "ticker must not be null");

        if (maximumSize <= 0) {
            throw new IllegalArgumentException("maximumSize must be greater than 0");
        }
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive");
        }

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
        Objects.requireNonNull(query, "query must not be null");
        CacheKey key = CacheKey.from(delegate.name(), query);
        return cache.get(key, ignored -> delegate.lookup(query));
    }

    public long estimatedSize() {
        return cache.estimatedSize();
    }

    public void invalidateAll() {
        cache.invalidateAll();
    }

    private record CacheKey(String sourceName, ExternalQueryType type, String normalizedTerm) {
        static CacheKey from(String sourceName, ExternalQuery query) {
            String normalizedSource = sourceName == null ? "" : sourceName.strip().toLowerCase(Locale.ROOT);
            String normalizedTerm = query.term().strip().toLowerCase(Locale.ROOT);
            return new CacheKey(normalizedSource, query.type(), normalizedTerm);
        }
    }
}
