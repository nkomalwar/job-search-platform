package com.nkomalwar.jobsearch.common.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import com.nkomalwar.jobsearch.common.domain.MarketSignal;
import com.nkomalwar.jobsearch.common.domain.OutreachMessage;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the on-the-wire contract for events: subtypes round-trip through Jackson and
 * deserialize back to their concrete type via the {@code eventType} discriminator. This
 * is the contract every Kafka producer/consumer relies on.
 */
class JobSearchEventSerdeTest {

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private Job sampleJob() {
        return new Job(
                JobSource.GREENHOUSE,
                "12345",
                "Acme",
                "Principal Backend Engineer",
                "Dubai, UAE",
                "https://boards.greenhouse.io/acme/jobs/12345",
                "We are hiring a principal engineer...",
                Instant.parse("2026-07-01T10:00:00Z"));
    }

    @Test
    void discoveredEventRoundTripsAsPolymorphicType() throws Exception {
        JobSearchEvent event = JobDiscoveredEvent.of(sampleJob(), Instant.parse("2026-07-24T09:00:00Z"));

        String json = mapper.writeValueAsString(event);
        assertTrue(json.contains("\"eventType\":\"JobDiscovered\""), "discriminator must be written");

        JobSearchEvent back = mapper.readValue(json, JobSearchEvent.class);
        assertInstanceOf(JobDiscoveredEvent.class, back);
        assertEquals(event.jobKey(), back.jobKey());
        assertEquals("greenhouse:12345", back.jobKey());
    }

    @Test
    void analyzedEventRoundTrips() throws Exception {
        AnalysisResult analysis = new AnalysisResult(
                88, 92, 70, List.of("Terraform"), AnalysisResult.Priority.HIGH, "Strong backend fit.");
        JobSearchEvent event =
                JobAnalyzedEvent.of(sampleJob(), analysis, Instant.parse("2026-07-24T09:05:00Z"));

        JobSearchEvent back = mapper.readValue(mapper.writeValueAsString(event), JobSearchEvent.class);

        JobAnalyzedEvent analyzed = assertInstanceOf(JobAnalyzedEvent.class, back);
        assertEquals(AnalysisResult.Priority.HIGH, analyzed.analysis().priority());
        assertEquals(analysis.overallScore(), analyzed.analysis().overallScore());
    }

    @Test
    void contactsEnrichedEventRoundTrips() throws Exception {
        Contact lead = new Contact("Engineering Hiring Manager", "Hiring Manager",
                "https://www.linkedin.com/search/results/people/?keywords=Acme%20engineering%20manager",
                null, 65, "Role-based lead inferred from company + title.");
        JobSearchEvent event = ContactsEnrichedEvent.of(
                sampleJob(), List.of(lead), Instant.parse("2026-07-24T09:10:00Z"));

        String json = mapper.writeValueAsString(event);
        assertTrue(json.contains("\"eventType\":\"ContactsEnriched\""), "discriminator must be written");

        JobSearchEvent back = mapper.readValue(json, JobSearchEvent.class);
        ContactsEnrichedEvent enriched = assertInstanceOf(ContactsEnrichedEvent.class, back);
        assertEquals("greenhouse:12345", enriched.jobKey());
        assertEquals("Acme", enriched.job().company());
        assertEquals(1, enriched.contacts().size());
        assertEquals("Engineering Hiring Manager", enriched.contacts().get(0).name());
        assertEquals(65, enriched.contacts().get(0).confidence());
    }

    @Test
    void outreachDraftedEventRoundTrips() throws Exception {
        OutreachMessage note = new OutreachMessage("Engineering Hiring Manager",
                OutreachMessage.Channel.LINKEDIN, null,
                "Hi — I lead backend platforms and noticed your Principal role. Would love to connect.");
        OutreachMessage email = new OutreachMessage("Technical Recruiter",
                OutreachMessage.Channel.EMAIL, "Principal Backend Engineer — strong fit",
                "Hello,\n\nI'm reaching out about the Principal Backend Engineer role...");
        JobSearchEvent event = OutreachDraftedEvent.of(
                "greenhouse:12345", List.of(note, email), Instant.parse("2026-07-24T09:15:00Z"));

        String json = mapper.writeValueAsString(event);
        assertTrue(json.contains("\"eventType\":\"OutreachDrafted\""), "discriminator must be written");

        JobSearchEvent back = mapper.readValue(json, JobSearchEvent.class);
        OutreachDraftedEvent drafted = assertInstanceOf(OutreachDraftedEvent.class, back);
        assertEquals(2, drafted.messages().size());
        assertEquals(OutreachMessage.Channel.LINKEDIN, drafted.messages().get(0).channel());
        assertEquals("Principal Backend Engineer — strong fit", drafted.messages().get(1).subject());
    }

    @Test
    void marketSignalEventRoundTrips() throws Exception {
        MarketSignal signal = new MarketSignal(
                List.of("Java", "Kafka", "Kubernetes"),
                MarketSignal.Seniority.PRINCIPAL,
                MarketSignal.RemotePolicy.HYBRID,
                180_000, 220_000, "USD",
                "Principal backend role leaning on event-driven infra.");
        JobSearchEvent event = MarketSignalEvent.of(
                sampleJob(), signal, Instant.parse("2026-07-24T09:20:00Z"));

        String json = mapper.writeValueAsString(event);
        assertTrue(json.contains("\"eventType\":\"MarketSignal\""), "discriminator must be written");

        JobSearchEvent back = mapper.readValue(json, JobSearchEvent.class);
        MarketSignalEvent market = assertInstanceOf(MarketSignalEvent.class, back);
        assertEquals("greenhouse:12345", market.jobKey());
        assertEquals("Acme", market.job().company());
        assertEquals(MarketSignal.Seniority.PRINCIPAL, market.signal().seniority());
        assertEquals(MarketSignal.RemotePolicy.HYBRID, market.signal().remotePolicy());
        assertEquals(List.of("Java", "Kafka", "Kubernetes"), market.signal().technologies());
        assertEquals(220_000, market.signal().compensationMax());
    }
}
