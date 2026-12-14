package com.team.config;

import com.team.config.ExternalSourcesProperties.SourceProperties;
import com.team.external.CachedExternalSource;
import com.team.external.ExternalSource;
import com.team.external.OpenLibraryExternalSource;
import com.team.external.RateLimitedExternalSource;
import com.team.external.ResilientExternalSource;
import com.team.external.WikidataExternalSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/**
 * Εκθέτει τις εξωτερικές πηγές ως beans, τυλιγμένες με rate limiter, retry/circuit breaker και cache.
 * Η σειρά είναι Cached(Resilient(RateLimited(source))): οι cache hits δεν καταναλώνουν permits,
 * κάθε retry καταναλώνει permit και το ανοιχτό κύκλωμα δεν καταναλώνει.
 * Εκθέτουμε ΜΟΝΟ την decorated πηγή, γιατί το ExternalSourceRegistry δεν δέχεται διπλό όνομα.
 */
@Configuration
@EnableConfigurationProperties(ExternalSourcesProperties.class)
public class ExternalSourcesConfig {

    @Bean
    public ExternalSource wikidataExternalSource(ObjectMapper objectMapper,
                                                 ExternalSourcesProperties properties) {
        return decorate(new WikidataExternalSource(objectMapper), properties.wikidata(), properties);
    }

    @Bean
    public ExternalSource openLibraryExternalSource(ObjectMapper objectMapper,
                                                    ExternalSourcesProperties properties) {
        return decorate(new OpenLibraryExternalSource(objectMapper), properties.openLibrary(), properties);
    }

    private static ExternalSource decorate(ExternalSource raw, SourceProperties props,
                                           ExternalSourcesProperties all) {
        ExternalSource limited = new RateLimitedExternalSource(
                raw,
                props.rateLimit().limitForPeriod(),
                props.rateLimit().refreshPeriod(),
                props.rateLimit().timeout());

        ExternalSource resilient = new ResilientExternalSource(
                limited,
                ResilientExternalSource.retryOf(
                        raw.name(), all.retry().maxAttempts(), all.retry().initialWait()),
                ResilientExternalSource.circuitBreakerOf(
                        raw.name(),
                        all.circuitBreaker().slidingWindowSize(),
                        all.circuitBreaker().minimumCalls(),
                        all.circuitBreaker().failureRateThreshold(),
                        all.circuitBreaker().openWait()));

        return new CachedExternalSource(
                resilient,
                props.cache().maximumSize(),
                props.cache().ttl());
    }
}