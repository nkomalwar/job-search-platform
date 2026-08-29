package com.nkomalwar.jobsearch.resume.service;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import com.nkomalwar.jobsearch.common.event.ResumeDraftedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.telemetry.AgentRunPublisher;
import com.nkomalwar.jobsearch.common.telemetry.AgentTelemetry;
import com.nkomalwar.jobsearch.resume.llm.FakeResumeWriter;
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
 * Verifies drafting behaviour with the fake writer and a mocked KafkaTemplate: eligible
 * jobs produce a {@code resume.drafted} event with non-empty Markdown; below-threshold jobs
 * are skipped and nothing is published.
 */
class ResumeServiceTest {

    private final CandidateProfile profile = new CandidateProfile("Principal engineer. Java, Kafka, AWS.");
    private final Clock clock = Clock.fixed(Instant.parse("2026-07-24T09:00:00Z"), ZoneOffset.UTC);

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, Object> kafka = mock(KafkaTemplate.class);

    private final AgentTelemetry telemetry =
            new AgentTelemetry(mock(AgentRunPublisher.class), new SimpleMeterRegistry(), clock);

    private final ResumeService service =
            new ResumeService(new FakeResumeWriter(), profile, kafka, telemetry, clock, 70, "fake");

    private Job job() {
        return new Job(JobSource.GREENHOUSE, "1", "acme", "Principal Backend Engineer",
                "Dubai, UAE", "url", "Java, Spring, Kafka.", Instant.parse("2026-07-01T10:00:00Z"));
    }

    private AnalysisResult analysis(int overallDriver) {
        // resumeFit drives most of the blended score; set the others to match.
        return new AnalysisResult(overallDriver, overallDriver, overallDriver,
                List.of("terraform"), AnalysisResult.Priority.HIGH, "Strong fit.");
    }

    @Test
    void draftsAndPublishesForEligibleJob() {
        Optional<ResumeDraftedEvent> result = service.draftIfEligible(job(), analysis(90));

        assertThat(result).isPresent();
        assertThat(result.get().resumeMarkdown()).contains("Resume — tailored for");
        assertThat(result.get().coverLetterMarkdown()).contains("Cover letter");

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(kafka).send(eq(Topics.RESUME_DRAFTED), eq("greenhouse:1"), payload.capture());
        assertThat(payload.getValue()).isInstanceOf(ResumeDraftedEvent.class);
    }

    @Test
    void skipsBelowThresholdAndPublishesNothing() {
        Optional<ResumeDraftedEvent> result = service.draftIfEligible(job(), analysis(40));

        assertThat(result).isEmpty();
        verify(kafka, never()).send(any(), any(), any());
    }
}
