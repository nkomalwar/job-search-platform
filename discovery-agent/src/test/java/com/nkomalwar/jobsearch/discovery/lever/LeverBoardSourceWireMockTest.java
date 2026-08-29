package com.nkomalwar.jobsearch.discovery.lever;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import com.nkomalwar.jobsearch.discovery.config.DiscoveryProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lever discovery over a real HTTP round-trip (WireMock serving the Lever postings API from a
 * JSON fixture): fetch → normalize, exercising the bare-array decode that distinguishes Lever
 * from Greenhouse's object-wrapped response.
 */
class LeverBoardSourceWireMockTest {

    private WireMockServer wireMock;
    private LeverBoardSource source;

    @BeforeEach
    void setUp() throws Exception {
        wireMock = new WireMockServer(wireMockConfig().dynamicPort());
        wireMock.start();

        String body = new String(
                new ClassPathResource("lever-postings.json").getInputStream().readAllBytes(),
                StandardCharsets.UTF_8);
        wireMock.stubFor(get(urlPathEqualTo("/acme"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));

        var properties = new DiscoveryProperties(
                "0 0 0 * * *",
                new DiscoveryProperties.Greenhouse("http://unused", List.of()),
                new DiscoveryProperties.Lever(wireMock.baseUrl(), List.of("acme")));

        var client = new LeverClient(RestClient.builder().build(), properties);
        source = new LeverBoardSource(properties, client, new LeverNormalizer());
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    @Test
    void discoversValidPostingsAndSkipsMalformed() {
        List<Job> jobs = source.discover();

        // Fixture has 3 postings: 2 valid + 1 blank-title (skipped).
        assertThat(jobs).hasSize(2);
        assertThat(jobs).allMatch(j -> j.source() == JobSource.LEVER);
        assertThat(jobs).extracting(Job::jobKey)
                .containsExactly("lever:aaaa-1111", "lever:bbbb-2222");
    }

    @Test
    void reportsItsSourceName() {
        assertThat(source.name()).isEqualTo("lever");
    }
}
