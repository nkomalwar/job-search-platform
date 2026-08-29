package com.nkomalwar.jobsearch.discovery.service;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.telemetry.AgentRunPublisher;
import com.nkomalwar.jobsearch.common.telemetry.AgentTelemetry;
import com.nkomalwar.jobsearch.discovery.config.DiscoveryProperties;
import com.nkomalwar.jobsearch.discovery.greenhouse.GreenhouseBoardSource;
import com.nkomalwar.jobsearch.discovery.greenhouse.GreenhouseClient;
import com.nkomalwar.jobsearch.discovery.greenhouse.GreenhouseNormalizer;
import com.nkomalwar.jobsearch.discovery.kafka.JobEventPublisher;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * End-to-end discovery flow against a real HTTP round-trip (WireMock serving the Greenhouse
 * board API from a JSON fixture): fetch → normalize → dedup → publish. The publisher is
 * mocked to assert exactly what would hit Kafka without needing a broker.
 */
class DiscoveryServiceWireMockTest {

    private WireMockServer wireMock;
    private JobEventPublisher publisher;
    private DiscoveryService service;

    @BeforeEach
    void setUp() throws Exception {
        wireMock = new WireMockServer(wireMockConfig().dynamicPort());
        wireMock.start();

        String body = new String(
                new ClassPathResource("greenhouse-jobs.json").getInputStream().readAllBytes(),
                StandardCharsets.UTF_8);
        wireMock.stubFor(get(urlPathEqualTo("/acme/jobs"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));

        var properties = new DiscoveryProperties(
                "0 0 0 * * *",
                new DiscoveryProperties.Greenhouse(wireMock.baseUrl(), List.of("acme")),
                null);

        var client = new GreenhouseClient(RestClient.builder().build(), properties);
        var greenhouseSource = new GreenhouseBoardSource(properties, client, new GreenhouseNormalizer());
        publisher = mock(JobEventPublisher.class);
        // Real telemetry over an in-memory meter registry + a mock run publisher — exercises
        // the instrumentation path (timing, run-event publish) without a Kafka broker.
        var telemetry = new AgentTelemetry(
                mock(AgentRunPublisher.class), new SimpleMeterRegistry(), Clock.systemUTC());
        service = new DiscoveryService(
                List.of(greenhouseSource), new InMemorySeenJobRegistry(), publisher, telemetry);
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    @Test
    void publishesEachValidJobOnceAndSkipsMalformed() {
        int published = service.discoverAll();

        // Fixture has 3 jobs: 2 valid + 1 blank-title (skipped).
        assertThat(published).isEqualTo(2);
        verify(publisher, times(2)).publishDiscovered(any(Job.class));
    }

    @Test
    void secondRunSuppressesUnchangedJobs() {
        service.discoverAll();
        int secondRun = service.discoverAll();

        // Same postings, unchanged updated_at → dedup suppresses re-publishing.
        assertThat(secondRun).isEqualTo(0);
        verify(publisher, times(2)).publishDiscovered(any(Job.class));
    }
}
