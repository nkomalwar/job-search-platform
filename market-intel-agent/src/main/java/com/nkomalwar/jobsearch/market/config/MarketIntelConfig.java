package com.nkomalwar.jobsearch.market.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Shared beans for the market-intel agent. No candidate profile here — Market Intel is
 * candidate-agnostic (it reads the market, not the fit), so it needs only an injectable clock
 * for deterministic {@code occurredAt} stamping in tests.
 */
@Configuration
public class MarketIntelConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
