package com.team.config;

import com.team.external.ExternalSource;
import com.team.external.OpenLibraryExternalSource;
import com.team.external.ResilientExternalSource;
import com.team.external.WikidataExternalSource;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectMapper;
/**
 * Εκθέτει μία πηγή ανά όνομα, ήδη τυλιγμένη με retry και circuit breaker (E5-S5).
 * Τα ακατέργαστα clients ΔΕΝ είναι beans: το registry πετά σφάλμα σε διπλό όνομα.
 * Τα όρια διαβάζονται από το application.yml (app.external.*).
 */
@Configuration
public class ExternalSourcesConfig {

    private final int maxAttempts;
    private final Duration initialWait;
    private final int windowSize;
    private final int minimumCalls;
    private final float failureRate;
    private final Duration openWait;

    public ExternalSourcesConfig(
            @Value("${app.external.retry.max-attempts:2}") int maxAttempts,
            @Value("${app.external.retry.initial-wait:200ms}") Duration initialWait,
            @Value("${app.external.circuit-breaker.sliding-window-size:10}") int windowSize,
            @Value("${app.external.circuit-breaker.minimum-calls:5}") int minimumCalls,
            @Value("${app.external.circuit-breaker.failure-rate-threshold:50}") float failureRate,
            @Value("${app.external.circuit-breaker.open-wait:10s}") Duration openWait) {
        this.maxAttempts = maxAttempts;
        this.initialWait = initialWait;
        this.windowSize = windowSize;
        this.minimumCalls = minimumCalls;
        this.failureRate = failureRate;
        this.openWait = openWait;
    }

    @Bean
    ExternalSource wikidataExternalSource(ObjectMapper objectMapper) {
        return decorate(new WikidataExternalSource(objectMapper));
    }

    @Bean
    ExternalSource openLibraryExternalSource(ObjectMapper objectMapper) {
        return decorate(new OpenLibraryExternalSource(objectMapper));
    }

    private ExternalSource decorate(ExternalSource raw) {
        return new ResilientExternalSource(
                raw,
                ResilientExternalSource.retryOf(raw.name(), maxAttempts, initialWait),
                ResilientExternalSource.circuitBreakerOf(raw.name(), windowSize, minimumCalls, failureRate, openWait));
    }
}