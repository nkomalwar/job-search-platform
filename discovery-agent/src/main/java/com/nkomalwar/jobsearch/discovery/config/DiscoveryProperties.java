package com.nkomalwar.jobsearch.discovery.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Type-safe binding for the {@code discovery.*} configuration.
 *
 * @param pollCron   Spring cron expression controlling how often boards are polled
 * @param greenhouse Greenhouse-specific settings (the boards to poll)
 * @param lever      Lever-specific settings (the boards to poll)
 */
@ConfigurationProperties(prefix = "discovery")
public record DiscoveryProperties(
        String pollCron,
        Greenhouse greenhouse,
        Lever lever
) {

    /**
     * @param baseUrl   Greenhouse board API base (overridable so tests point at WireMock)
     * @param companies board slugs to poll — the segment in {@code boards.greenhouse.io/<slug>}
     */
    public record Greenhouse(
            String baseUrl,
            List<String> companies
    ) {
    }

    /**
     * @param baseUrl   Lever postings API base (overridable so tests point at WireMock)
     * @param companies board slugs to poll — the segment in {@code jobs.lever.co/<slug>}
     */
    public record Lever(
            String baseUrl,
            List<String> companies
    ) {
    }

    /** Lever config with an empty company list when the {@code discovery.lever} block is absent. */
    public Lever lever() {
        return lever != null ? lever : new Lever(null, List.of());
    }
}
