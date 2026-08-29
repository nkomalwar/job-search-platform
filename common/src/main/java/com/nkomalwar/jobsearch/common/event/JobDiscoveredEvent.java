package com.nkomalwar.jobsearch.common.event;

import com.nkomalwar.jobsearch.common.domain.Job;

import java.time.Instant;
import java.util.UUID;

/**
 * Emitted by the Discovery Agent when a new (or updated) posting is normalized.
 *
 * <p>Published to the {@code jobs.discovered} topic. Consumed by the Job Analysis Agent
 * and by the Tracker (to persist the raw opportunity).</p>
 */
public record JobDiscoveredEvent(
        String eventId,
        String jobKey,
        Instant occurredAt,
        Job job
) implements JobSearchEvent {

    /** Factory that stamps a fresh event id and derives the correlation key from the job. */
    public static JobDiscoveredEvent of(Job job, Instant occurredAt) {
        return new JobDiscoveredEvent(UUID.randomUUID().toString(), job.jobKey(), occurredAt, job);
    }
}
