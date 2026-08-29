package com.nkomalwar.jobsearch.networking.service;

import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import com.nkomalwar.jobsearch.common.event.OutreachDraftedEvent;
import com.nkomalwar.jobsearch.common.event.Topics;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.telemetry.AgentRunPublisher;
import com.nkomalwar.jobsearch.common.telemetry.AgentTelemetry;
import com.nkomalwar.jobsearch.networking.llm.FakeNetworkingWriter;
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
 * Verifies drafting behaviour with the fake writer and a mocked KafkaTemplate: leads produce an
 * {@code outreach.drafted} event with one message per lead; an empty lead set is skipped and
 * nothing is published.
 */
class NetworkingServiceTest {

    private final CandidateProfile profile = new CandidateProfile("Principal engineer. Java, Kafka, AWS.");
    private final Clock clock = Clock.fixed(Instant.parse("2026-07-24T09:00:00Z"), ZoneOffset.UTC);

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, Object> kafka = mock(KafkaTemplate.class);

    private final AgentTelemetry telemetry =
            new AgentTelemetry(mock(AgentRunPublisher.class), new SimpleMeterRegistry(), clock);

    private final NetworkingService service =
            new NetworkingService(new FakeNetworkingWriter(), profile, kafka, telemetry, clock, "fake");

    private Job job() {
        return new Job(JobSource.GREENHOUSE, "1", "acme", "Principal Backend Engineer",
                "Dubai, UAE", "url", "Java, Spring, Kafka.", Instant.parse("2026-07-01T10:00:00Z"));
    }

    private Contact linkedInLead() {
        return new Contact("Engineering Hiring Manager", "Hiring Manager @ acme",
                "https://www.linkedin.com/search/results/people/?keywords=acme", null, 80, "Role-based lead.");
    }

    private Contact emailLead() {
        return new Contact("Talent Team", "Recruiter", null, "jobs@acme.example", 55, "Public alias.");
    }

    @Test
    void draftsOneMessagePerLeadAndPublishes() {
        Optional<OutreachDraftedEvent> result =
                service.draftOutreach(job(), List.of(linkedInLead(), emailLead()));

        assertThat(result).isPresent();
        assertThat(result.get().jobKey()).isEqualTo("greenhouse:1");
        assertThat(result.get().messages()).hasSize(2);
        // The lead with an email gets an EMAIL draft (with a subject); the other a LinkedIn note.
        assertThat(result.get().messages())
                .anyMatch(m -> m.channel() == com.nkomalwar.jobsearch.common.domain.OutreachMessage.Channel.EMAIL
                        && m.subject() != null)
                .anyMatch(m -> m.channel() == com.nkomalwar.jobsearch.common.domain.OutreachMessage.Channel.LINKEDIN
                        && m.subject() == null);

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(kafka).send(eq(Topics.OUTREACH_DRAFTED), eq("greenhouse:1"), payload.capture());
        assertThat(payload.getValue()).isInstanceOf(OutreachDraftedEvent.class);
    }

    @Test
    void skipsWhenNoLeadsAndPublishesNothing() {
        Optional<OutreachDraftedEvent> result = service.draftOutreach(job(), List.of());

        assertThat(result).isEmpty();
        verify(kafka, never()).send(any(), any(), any());
    }
}
