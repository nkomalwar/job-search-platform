package com.nkomalwar.jobsearch.discovery.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import java.time.Clock;

/**
 * Wiring for the discovery agent: the shared board HTTP client and a {@link Clock} (injected
 * so event timestamps are deterministic in tests).
 */
@Configuration
@EnableConfigurationProperties(DiscoveryProperties.class)
public class DiscoveryConfig {

    @Bean
    RestClient boardRestClient() {
        // Base URL is applied per-request in each board client (absolute URLs), keeping this
        // bean reusable across sources and easy to point at WireMock in tests.
        return RestClient.builder()
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().add("Accept", "application/json");
                    return execution.execute(request, body);
                })
                .build();
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
