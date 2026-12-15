package com.team.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Όρια, cache, retry και circuit breaker των εξωτερικών πηγών, από το application.yml (app.external.*).
 */
@ConfigurationProperties(prefix = "app.external")
public record ExternalSourcesProperties(
        SourceProperties wikidata,
        SourceProperties openLibrary,
        Retry retry,
        CircuitBreaker circuitBreaker) {

    /** Ρυθμίσεις μίας πηγής. */
    public record SourceProperties(RateLimit rateLimit, Cache cache) {
    }

    /** Όριο συχνότητας: πόσα αιτήματα ανά περίοδο και πόσο περιμένουμε για permit. */
    public record RateLimit(int limitForPeriod, Duration refreshPeriod, Duration timeout) {
    }

    /** Cache: μέγιστο πλήθος εγγραφών και χρόνος ζωής. */
    public record Cache(long maximumSize, Duration ttl) {
    }

    /** Retry: συνολικός αριθμός προσπαθειών (η πρώτη κλήση μετράει) και αρχική αναμονή. */
    public record Retry(int maxAttempts, Duration initialWait) {
    }

    /** Circuit breaker. */
    public record CircuitBreaker(int slidingWindowSize, int minimumCalls,
                                 float failureRateThreshold, Duration openWait) {
    }
}