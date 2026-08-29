package com.nkomalwar.jobsearch.analysis.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Shared beans for the analysis agent. */
@Configuration
public class AnalysisConfig {

    /** Injected into services so event timestamps are deterministic in tests. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
