package com.nkomalwar.jobsearch.common.event;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.time.Instant;

/**
 * Base type for every event that flows across the job-search choreography.
 *
 * <p>Events are polymorphic on the Kafka wire: Jackson writes an {@code eventType}
 * discriminator (see {@link JsonTypeInfo}) so a single consumer can deserialize any
 * subtype. This mirrors the {@code SagaEvent} convention from the event-driven-saga
 * project.</p>
 *
 * <p>Every event carries:</p>
 * <ul>
 *   <li>{@code eventId} — unique id for this event instance (idempotency / dedup);</li>
 *   <li>{@code jobKey} — the correlation id that ties all events for one opportunity
 *       together across services, used for tracing the {@code discovered -> analyzed ->
 *       drafted} flow;</li>
 *   <li>{@code occurredAt} — when the producing service emitted the event.</li>
 * </ul>
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "eventType")
@JsonSubTypes({
        @JsonSubTypes.Type(value = JobDiscoveredEvent.class, name = "JobDiscovered"),
        @JsonSubTypes.Type(value = JobAnalyzedEvent.class, name = "JobAnalyzed"),
        @JsonSubTypes.Type(value = ResumeDraftedEvent.class, name = "ResumeDrafted"),
        @JsonSubTypes.Type(value = ContactsEnrichedEvent.class, name = "ContactsEnriched"),
        @JsonSubTypes.Type(value = OutreachDraftedEvent.class, name = "OutreachDrafted"),
        @JsonSubTypes.Type(value = MarketSignalEvent.class, name = "MarketSignal")
})
public sealed interface JobSearchEvent
        permits JobDiscoveredEvent, JobAnalyzedEvent, ResumeDraftedEvent, ContactsEnrichedEvent,
        OutreachDraftedEvent, MarketSignalEvent {

    String eventId();

    /** Correlation id tying every event for one opportunity together. */
    String jobKey();

    Instant occurredAt();
}
