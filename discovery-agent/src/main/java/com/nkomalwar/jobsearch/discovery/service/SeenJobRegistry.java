package com.nkomalwar.jobsearch.discovery.service;

import com.nkomalwar.jobsearch.common.domain.Job;

/**
 * Dedup for the discovery agent, so an unchanged posting is not re-published on every poll.
 * Keyed by {@code jobKey}; the stored value is a change-signature (the source {@code updated_at}),
 * so a genuinely updated posting re-publishes while an identical one is suppressed.
 *
 * <p>A port with two adapters, chosen by Spring profile — the same fake-vs-real pattern the LLM
 * ports use. {@link InMemorySeenJobRegistry} (default) is fine for a single dev instance but
 * resets on restart; {@link RedisSeenJobRegistry} (profile {@code redis}) survives restarts and is
 * shared across instances, so horizontally-scaled discovery doesn't double-publish. Either way this
 * is an optimization, not the durable source of truth — the tracker's unique constraint on
 * ({@code source}, {@code external_id}) is the real dedup guarantee, and at-least-once redelivery
 * is idempotently upserted downstream.</p>
 */
public interface SeenJobRegistry {

    /**
     * Records the job as seen and reports whether it is new or changed since last seen.
     *
     * @return {@code true} if this job should be published (new or updated), {@code false}
     *         if an identical version was already published
     */
    boolean isNewOrChanged(Job job);

    /** The change-signature stored per job — a genuinely updated posting changes it. */
    static String signatureOf(Job job) {
        return job.updatedAt() != null ? job.updatedAt().toString() : "";
    }
}
