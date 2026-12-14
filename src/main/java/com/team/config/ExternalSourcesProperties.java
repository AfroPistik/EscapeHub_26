package com.team.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Όρια και cache των εξωτερικών πηγών, από το application.yml (app.external.*).
 */
@ConfigurationProperties(prefix = "app.external")
public record ExternalSourcesProperties(SourceProperties wikidata, SourceProperties openLibrary) {

    /** Ρυθμίσεις μίας πηγής. */
    public record SourceProperties(RateLimit rateLimit, Cache cache) {
    }

    /** Όριο συχνότητας: πόσα αιτήματα ανά περίοδο και πόσο περιμένουμε για permit. */
    public record RateLimit(int limitForPeriod, Duration refreshPeriod, Duration timeout) {
    }

    /** Cache: μέγιστο πλήθος εγγραφών και χρόνος ζωής. */
    public record Cache(long maximumSize, Duration ttl) {
    }
}