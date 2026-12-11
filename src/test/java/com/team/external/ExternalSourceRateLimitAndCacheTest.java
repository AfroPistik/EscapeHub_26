package com.team.external;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ExternalSourceRateLimitAndCacheTest {

    @Test
    void rateLimiterBlocksRequestsAboveLimitWithRateLimitedKind() {
        MockExternalSource upstream = new MockExternalSource("wikidata");
        RateLimitedExternalSource rateLimited = new RateLimitedExternalSource(
                upstream,
                2,
                Duration.ofMinutes(1),
                Duration.ZERO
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
        assertEquals(2, upstream.calls().size());
    }

    @Test
    void permitsResetAfterRefreshPeriod() {
        MockExternalSource upstream = new MockExternalSource("wikidata");
        RateLimitedExternalSource rateLimited = new RateLimitedExternalSource(
                upstream,
                1,
                Duration.ofMillis(80),
                Duration.ZERO
        );

        rateLimited.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Ada Lovelace"));
        assertThrows(
                ExternalSourceException.class,
                () -> rateLimited.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Alan Turing"))
        );

        assertThrows(AssertionError.class, () -> {
            // Έλεγχος ότι μετά την αναμονή επανέρχεται το permit
            try {
                Thread.sleep(120);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            ExternalResult next = rateLimited.lookup(new ExternalQuery(ExternalQueryType.PERSON, "Grace Hopper"));
            assertNotNull(next);
            if (upstream.calls().size() != 2) {
                throw new AssertionError("Expected 2 upstream calls, got " + upstream.calls().size());
            }
        });
    }

    @Test
    void cacheReturnsCachedResultWithoutCallingUpstreamOrConsumingRateLimit() {
        MockExternalSource upstream = new MockExternalSource("wikidata");
        RateLimitedExternalSource rateLimited = new RateLimitedExternalSource(
                upstream,
                1,
                Duration.ofMinutes(1),
                Duration.ZERO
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
    void cacheExpiresAtTtlBoundaryWithFakeTicker() {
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

        // 9s: ακόμη εντός TTL
        nanos.addAndGet(Duration.ofSeconds(9).toNanos());
        cachedSource.lookup(query);
        assertEquals(1, upstream.calls().size());

        // +1s = 10s: λήξη ακριβώς στο όριο του TTL
        nanos.addAndGet(Duration.ofSeconds(1).toNanos());
        cachedSource.lookup(query);
        assertEquals(2, upstream.calls().size());
    }

    @Test
    void concurrentIdenticalQueriesExecuteSingleUpstreamLookup() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        ExternalSource slowUpstream = new ExternalSource() {
            @Override
            public String name() {
                return "wikidata";
            }

            @Override
            public ExternalResult lookup(ExternalQuery query) {
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                calls.incrementAndGet();
                return ExternalResult.empty(name(), query, java.time.Instant.EPOCH);
            }
        };

        RateLimitedExternalSource rateLimited = new RateLimitedExternalSource(
                slowUpstream,
                1,
                Duration.ofMinutes(1),
                Duration.ZERO
        );
        CachedExternalSource cachedSource = new CachedExternalSource(
                rateLimited,
                100,
                Duration.ofMinutes(5)
        );

        ExternalQuery query = new ExternalQuery(ExternalQueryType.PERSON, "Nikola Tesla");
        CountDownLatch startLatch = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<ExternalResult> f1 = pool.submit(() -> {
                startLatch.await();
                return cachedSource.lookup(query);
            });
            Future<ExternalResult> f2 = pool.submit(() -> {
                startLatch.await();
                return cachedSource.lookup(query);
            });

            startLatch.countDown();
            assertNotNull(f1.get());
            assertNotNull(f2.get());
        }

        assertEquals(1, calls.get());
        assertEquals(1L, cachedSource.estimatedSize());
    }

    @Test
    void upstreamExceptionIsNotCachedAndDifferentQueriesStoreSeparateEntries() {
        AtomicInteger calls = new AtomicInteger();
        ExternalSource flakyUpstream = new ExternalSource() {
            @Override
            public String name() {
                return "wikidata";
            }

            @Override
            public ExternalResult lookup(ExternalQuery query) {
                int attempt = calls.incrementAndGet();
                if (attempt == 1 && "flaky".equals(query.term())) {
                    throw new ExternalSourceException(
                            ExternalSourceException.Kind.UPSTREAM_ERROR,
                            "Temporary upstream failure"
                    );
                }
                return ExternalResult.empty(name(), query, java.time.Instant.EPOCH);
            }
        };

        CachedExternalSource cachedSource = new CachedExternalSource(
                flakyUpstream,
                100,
                Duration.ofMinutes(5)
        );

        ExternalQuery flakyQuery = new ExternalQuery(ExternalQueryType.PERSON, "flaky");
        ExternalQuery secondQuery = new ExternalQuery(ExternalQueryType.PERSON, "stable");

        assertThrows(ExternalSourceException.class, () -> cachedSource.lookup(flakyQuery));
        assertNotNull(cachedSource.lookup(flakyQuery));
        assertNotNull(cachedSource.lookup(secondQuery));
        assertEquals(2, calls.get());
        assertEquals(2L, cachedSource.estimatedSize());

        cachedSource.invalidateAll();
        assertEquals(0L, cachedSource.estimatedSize());
    }

    @Test
    void invalidConstructorArgumentsThrow() {
        MockExternalSource dummy = new MockExternalSource("wikidata");

        assertThrows(NullPointerException.class,
                () -> new RateLimitedExternalSource(null, 1, Duration.ofSeconds(1), Duration.ZERO));
        assertThrows(NullPointerException.class,
                () -> new RateLimitedExternalSource(dummy, 1, null, Duration.ZERO));
        assertThrows(NullPointerException.class,
                () -> new RateLimitedExternalSource(dummy, 1, Duration.ofSeconds(1), null));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimitedExternalSource(dummy, 0, Duration.ofSeconds(1), Duration.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimitedExternalSource(dummy, -1, Duration.ofSeconds(1), Duration.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimitedExternalSource(dummy, 1, Duration.ZERO, Duration.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimitedExternalSource(dummy, 1, Duration.ofMillis(-5), Duration.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimitedExternalSource(dummy, 1, Duration.ofSeconds(1), Duration.ofMillis(-1)));

        assertThrows(NullPointerException.class,
                () -> new CachedExternalSource(null, 10, Duration.ofSeconds(1)));
        assertThrows(NullPointerException.class,
                () -> new CachedExternalSource(dummy, 10, null));
        assertThrows(IllegalArgumentException.class,
                () -> new CachedExternalSource(dummy, 0, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new CachedExternalSource(dummy, -5, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new CachedExternalSource(dummy, 10, Duration.ZERO));
    }
}