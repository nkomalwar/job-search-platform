package com.nkomalwar.jobsearch.common.event;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.MarketSignal;

import java.time.Instant;
import java.util.UUID;

/**
 * Emitted by the Market Intel Agent after reading the market signals out of a discovered posting.
 *
 * <p>Published to {@code market.signal}. Consumed by the Tracker, which persists the signal into
 * its own analytics read model (a standalone {@code market_signal} table, <em>not</em> hung off
 * the opportunity graph) so signals can be aggregated across many postings — top technologies,
 * hiring velocity by company, seniority/remote distributions, compensation ranges.</p>
 *
 * <p>Carries the {@link Job} inline (like {@link JobDiscoveredEvent} and {@link JobAnalyzedEvent})
 * so the tracker has company/title/timestamp context for its rollups without a cross-service
 * lookup.</p>
 *
 * @param job    the posting the signal was read from
 * @param signal the extracted market signal
 */
public record MarketSignalEvent(
        String eventId,
        String jobKey,
        Instant occurredAt,
        Job job,
        MarketSignal signal
) implements JobSearchEvent {

    /** Factory that stamps a fresh event id and derives the correlation key from the job. */
    public static MarketSignalEvent of(Job job, MarketSignal signal, Instant occurredAt) {
        return new MarketSignalEvent(UUID.randomUUID().toString(), job.jobKey(), occurredAt, job, signal);
    }
}
