package com.team.journal.internal;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
class JournalConfig {

    /** Το Clock εγχέεται ώστε τα tests να ελέγχουν τον χρόνο. */
    @Bean
    @ConditionalOnMissingBean(Clock.class)
    Clock journalClock() {
        return Clock.systemUTC();
    }
}