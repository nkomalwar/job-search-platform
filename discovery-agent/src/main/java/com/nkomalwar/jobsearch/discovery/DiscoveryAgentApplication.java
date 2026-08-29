package com.nkomalwar.jobsearch.discovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Discovery Agent — polls public job boards on a schedule, normalizes postings into the
 * canonical {@code Job} shape, dedupes, and publishes {@code jobs.discovered}.
 *
 * <p>Walking-skeleton source: the Greenhouse public board API (no auth, JSON, no scraping).
 * Scheduling is enabled here; the actual poll cadence lives in {@code application.yml}.</p>
 */
@SpringBootApplication
@EnableScheduling
public class DiscoveryAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(DiscoveryAgentApplication.class, args);
    }
}
