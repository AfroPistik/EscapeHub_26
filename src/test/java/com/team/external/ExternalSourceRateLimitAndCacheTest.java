package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ExternalSourceRateLimitAndCacheTest {

    @Test
    void rateLimiterBlocksRequestsAboveLimitWithFriendlyMessage() {
        MockExternalSource upstream = new MockExternalSource("wikidata");
        RateLimitedExternalSource rateLimited = new RateLimitedExternalSource(
                upstream,
                2,
                Duration.ofMinutes(1)
        );

        ExternalQuery q1 = new ExternalQuery(ExternalQueryType.PERSON, "Ada Lovelace");
        ExternalQuery q2 = new ExternalQuery(ExternalQueryType.PERSON, "Alan Turing");
        ExternalQuery q3 = new ExternalQuery(ExternalQueryType.PERSON, "Grace Hopper");

        rateLimited.lookup(q1);
        rateLimited.lookup(q2);

        ExternalSourceException ex = assertThrows(
                ExternalSourceException.class,
                () -> rateLimited.lookup(q3)
        );
        assertEquals(ExternalSourceException.Kind.RATE_LIMITED, ex.kind());
        assertEquals(RateLimitedExternalSource.FRIENDLY_RATE_LIMIT_MESSAGE, ex.getMessage());
        assertEquals(2, upstream.calls().size());
    }

    @Test
    void cacheReturnsCachedResultWithoutCallingUpstreamOrConsumingRateLimit() {
        MockExternalSource upstream = new MockExternalSource("wikidata");
        RateLimitedExternalSource rateLimited = new RateLimitedExternalSource(
                upstream,
                1,
                Duration.ofMinutes(1)
        );
        CachedExternalSource cachedSource = new CachedExternalSource(
                rateLimited,
                100,
                Duration.ofMinutes(5)
        );

        ExternalQuery query = new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley");

        ExternalResult first = cachedSource.lookup(query);
        ExternalResult second = cachedSource.lookup(query);
        ExternalResult third = cachedSource.lookup(query);

        assertSame(first, second);
        assertSame(first, third);
        assertEquals(1, upstream.calls().size());
    }

    @Test
    void cacheExpiresAfterTtlAndRequeriesUpstream() {
        AtomicLong nanos = new AtomicLong(0L);
        Ticker fakeTicker = nanos::get;

        MockExternalSource upstream = new MockExternalSource("wikidata");
        CachedExternalSource cachedSource = new CachedExternalSource(
                upstream,
                100,
                Duration.ofSeconds(10),
                fakeTicker
        );

        ExternalQuery query = new ExternalQuery(ExternalQueryType.PERSON, "Lord Byron");

        cachedSource.lookup(query);
        assertEquals(1, upstream.calls().size());

        // Πριν τη λήξη των 10s
        nanos.addAndGet(Duration.ofSeconds(9).toNanos());
        cachedSource.lookup(query);
        assertEquals(1, upstream.calls().size());

        // Μετά τη λήξη των 10s
        nanos.addAndGet(Duration.ofSeconds(2).toNanos());
        cachedSource.lookup(query);
        assertEquals(2, upstream.calls().size());
    }
}