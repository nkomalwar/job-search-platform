package com.nkomalwar.jobsearch.market.service;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import com.nkomalwar.jobsearch.common.domain.MarketSignal;
import com.nkomalwar.jobsearch.common.event.MarketSignalEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.common.telemetry.AgentRunPublisher;
import com.nkomalwar.jobsearch.common.telemetry.AgentTelemetry;
import com.nkomalwar.jobsearch.market.llm.FakeMarketAnalyst;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Verifies extraction behaviour with the fake analyst and a mocked KafkaTemplate: every posting
 * yields a {@code market.signal} event, and the heuristic analyst reads technologies, seniority,
 * remote policy, and a compensation range out of the JD text.
 */
class MarketServiceTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-07-24T09:00:00Z"), ZoneOffset.UTC);

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, Object> kafka = mock(KafkaTemplate.class);

    private final AgentTelemetry telemetry =
            new AgentTelemetry(mock(AgentRunPublisher.class), new SimpleMeterRegistry(), clock);

    private final MarketService service =
            new MarketService(new FakeMarketAnalyst(), kafka, telemetry, clock, "fake");

    private Job job(String title, String location, String description) {
        return new Job(JobSource.GREENHOUSE, "1", "acme", title, location, "url", description,
                Instant.parse("2026-07-01T10:00:00Z"));
    }

    @Test
    void extractsSignalAndPublishes() {
        Job job = job("Principal Backend Engineer", "Berlin, Germany (Hybrid)",
                "We use Java, Spring, and Kafka on Kubernetes. Salary range $180,000 - $220,000.");

        Optional<MarketSignalEvent> result = service.analyze(job);

        assertThat(result).isPresent();
        MarketSignalEvent event = result.get();
        assertThat(event.jobKey()).isEqualTo("greenhouse:1");
        MarketSignal signal = event.signal();
        assertThat(signal.seniority()).isEqualTo(MarketSignal.Seniority.PRINCIPAL);
        assertThat(signal.remotePolicy()).isEqualTo(MarketSignal.RemotePolicy.HYBRID);
        assertThat(signal.technologies()).contains("Java", "Spring", "Kafka", "Kubernetes");
        assertThat(signal.compensationMin()).isEqualTo(180_000);
        assertThat(signal.compensationMax()).isEqualTo(220_000);

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(kafka).send(eq(Topics.MARKET_SIGNAL), eq("greenhouse:1"), payload.capture());
        assertThat(payload.getValue()).isInstanceOf(MarketSignalEvent.class);
    }

    @Test
    void publishesEvenWithNoCompensationOrTech() {
        Job job = job("Office Coordinator", "On-site, London",
                "Support the team in our London office. No specific tooling required.");

        Optional<MarketSignalEvent> result = service.analyze(job);

        assertThat(result).isPresent();
        MarketSignal signal = result.get().signal();
        assertThat(signal.technologies()).isEmpty();
        assertThat(signal.compensationMin()).isNull();
        assertThat(signal.remotePolicy()).isEqualTo(MarketSignal.RemotePolicy.ONSITE);
        verify(kafka).send(eq(Topics.MARKET_SIGNAL), eq("greenhouse:1"), org.mockito.ArgumentMatchers.any());
    }
}
