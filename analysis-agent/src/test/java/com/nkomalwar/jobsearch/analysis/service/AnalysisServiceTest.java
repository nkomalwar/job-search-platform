package com.nkomalwar.jobsearch.analysis.service;

import com.nkomalwar.jobsearch.analysis.llm.FakeLlmAnalyst;
import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import com.nkomalwar.jobsearch.common.event.JobAnalyzedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.telemetry.AgentRunPublisher;
import com.nkomalwar.jobsearch.common.telemetry.AgentTelemetry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Verifies the analysis flow with the deterministic fake analyst and a mocked
 * KafkaTemplate — no broker, no LLM. Asserts scoring behaviour and that a
 * {@code jobs.analyzed} event with the right key + payload is published.
 */
class AnalysisServiceTest {

    private final CandidateProfile profile = new CandidateProfile("Principal backend engineer, Java/Kotlin, Kafka, AWS. Targeting Dubai.");
    private final Clock clock = Clock.fixed(Instant.parse("2026-07-24T09:00:00Z"), ZoneOffset.UTC);

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, Object> kafka = mock(KafkaTemplate.class);

    private final AgentTelemetry telemetry =
            new AgentTelemetry(mock(AgentRunPublisher.class), new SimpleMeterRegistry(), clock);

    private AnalysisService serviceWithThreshold(int threshold) {
        return new AnalysisService(new FakeLlmAnalyst(), profile, kafka, telemetry, clock, threshold, "fake");
    }

    private Job strongJob() {
        return new Job(JobSource.GREENHOUSE, "1", "acme",
                "Principal Backend Engineer",
                "Dubai, UAE (visa sponsorship)",
                "url",
                "Java, Kotlin, Spring, microservices, distributed systems, Kafka, AWS, GraphQL, event-driven.",
                Instant.parse("2026-07-01T10:00:00Z"));
    }

    private Job weakJob() {
        return new Job(JobSource.GREENHOUSE, "2", "acme",
                "Junior Frontend Developer", "Remote", "url",
                "HTML and CSS.", Instant.parse("2026-07-01T10:00:00Z"));
    }

    @Test
    void strongJobScoresHighAndPublishesAnalyzedEvent() {
        AnalysisResult result = serviceWithThreshold(70).analyzeAndPublish(strongJob());

        assertThat(result.overallScore()).isGreaterThanOrEqualTo(70);
        assertThat(result.priority()).isIn(AnalysisResult.Priority.HIGH, AnalysisResult.Priority.MEDIUM);

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(kafka).send(eq(Topics.JOBS_ANALYZED), eq("greenhouse:1"), payload.capture());
        assertThat(payload.getValue()).isInstanceOf(JobAnalyzedEvent.class);
        JobAnalyzedEvent event = (JobAnalyzedEvent) payload.getValue();
        assertThat(event.analysis().overallScore()).isEqualTo(result.overallScore());
    }

    @Test
    void weakJobScoresLowerThanStrongJob() {
        AnalysisService service = serviceWithThreshold(70);
        int strong = service.analyzeAndPublish(strongJob()).overallScore();
        int weak = service.analyzeAndPublish(weakJob()).overallScore();

        assertThat(weak).isLessThan(strong);
    }

    @Test
    void alwaysPublishesAnalyzedEventEvenBelowThreshold() {
        // Tracker needs every analysis; threshold only gates resume drafting downstream.
        serviceWithThreshold(200).analyzeAndPublish(weakJob());
        verify(kafka).send(eq(Topics.JOBS_ANALYZED), eq("greenhouse:2"), org.mockito.ArgumentMatchers.any());
    }
}
