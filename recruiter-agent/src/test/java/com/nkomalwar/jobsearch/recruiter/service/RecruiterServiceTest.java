package com.nkomalwar.jobsearch.recruiter.service;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import com.nkomalwar.jobsearch.common.event.ContactsEnrichedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.telemetry.AgentRunPublisher;
import com.nkomalwar.jobsearch.common.telemetry.AgentTelemetry;
import com.nkomalwar.jobsearch.recruiter.llm.FakeRecruiterEnricher;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Verifies enrichment behaviour with the fake enricher and a mocked KafkaTemplate: eligible
 * jobs produce a {@code contacts.enriched} event carrying leads; below-threshold jobs are
 * skipped and nothing is published.
 */
class RecruiterServiceTest {

    private final CandidateProfile profile = new CandidateProfile("Principal engineer. Java, Kafka, AWS.");
    private final Clock clock = Clock.fixed(Instant.parse("2026-07-24T09:00:00Z"), ZoneOffset.UTC);

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, Object> kafka = mock(KafkaTemplate.class);

    private final AgentTelemetry telemetry =
            new AgentTelemetry(mock(AgentRunPublisher.class), new SimpleMeterRegistry(), clock);

    private final RecruiterService service =
            new RecruiterService(new FakeRecruiterEnricher(), profile, kafka, telemetry, clock, 70, "fake");

    private Job job() {
        return new Job(JobSource.GREENHOUSE, "1", "acme", "Principal Backend Engineer",
                "Dubai, UAE", "url", "Java, Spring, Kafka.", Instant.parse("2026-07-01T10:00:00Z"));
    }

    private AnalysisResult analysis(int driver) {
        // Each dimension drives the blended overallScore; set them equal for a predictable gate.
        return new AnalysisResult(driver, driver, driver,
                List.of("terraform"), AnalysisResult.Priority.HIGH, "Strong fit.");
    }

    @Test
    void enrichesAndPublishesForEligibleJob() {
        Optional<ContactsEnrichedEvent> result = service.enrichIfEligible(job(), analysis(90));

        assertThat(result).isPresent();
        assertThat(result.get().jobKey()).isEqualTo("greenhouse:1");
        assertThat(result.get().contacts()).isNotEmpty();

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(kafka).send(eq(Topics.CONTACTS_ENRICHED), eq("greenhouse:1"), payload.capture());
        assertThat(payload.getValue()).isInstanceOf(ContactsEnrichedEvent.class);
    }

    @Test
    void skipsBelowThresholdAndPublishesNothing() {
        Optional<ContactsEnrichedEvent> result = service.enrichIfEligible(job(), analysis(40));

        assertThat(result).isEmpty();
        verify(kafka, never()).send(any(), any(), any());
    }
}
