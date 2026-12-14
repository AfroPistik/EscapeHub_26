package com.team.config;

import com.team.config.ExternalSourcesProperties.SourceProperties;
import com.team.external.CachedExternalSource;
import com.team.external.ExternalSource;
import com.team.external.OpenLibraryExternalSource;
import com.team.external.RateLimitedExternalSource;
import com.team.external.WikidataExternalSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/**
 * Εκθέτει τις εξωτερικές πηγές ως beans, τυλιγμένες με rate limiter και cache.
 * Η σειρά είναι Cached(RateLimited(source)): οι cache hits δεν καταναλώνουν permits.
 * Εκθέτουμε ΜΟΝΟ την decorated πηγή, γιατί το ExternalSourceRegistry δεν δέχεται διπλό όνομα.
 */
@Configuration
@EnableConfigurationProperties(ExternalSourcesProperties.class)
public class ExternalSourcesConfig {

    @Bean
    public ExternalSource wikidataExternalSource(ObjectMapper objectMapper,
                                                 ExternalSourcesProperties properties) {
        return decorate(new WikidataExternalSource(objectMapper), properties.wikidata());
    }

    @Bean
    public ExternalSource openLibraryExternalSource(ObjectMapper objectMapper,
                                                    ExternalSourcesProperties properties) {
        return decorate(new OpenLibraryExternalSource(objectMapper), properties.openLibrary());
    }

    private static ExternalSource decorate(ExternalSource raw, SourceProperties props) {
        ExternalSource limited = new RateLimitedExternalSource(
                raw,
                props.rateLimit().limitForPeriod(),
                props.rateLimit().refreshPeriod(),
                props.rateLimit().timeout());
        return new CachedExternalSource(
                limited,
                props.cache().maximumSize(),
                props.cache().ttl());
    }
}