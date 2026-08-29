package com.nkomalwar.jobsearch.common.event;

import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Emitted by the Recruiter Intel Agent after suggesting recruiter / hiring-manager leads for
 * an opportunity.
 *
 * <p>Published to {@code contacts.enriched}. Consumed by the Tracker (persists the contacts
 * against the opportunity) and by the Networking Agent (drafts outreach to the leads). Carries
 * the {@link Job} inline — like {@link JobAnalyzedEvent} — so a downstream consumer has the
 * company + role context to work from without a cross-service lookup. The leads are small, so
 * they ride inline too (each service owns its datastore — no cross-service DB writes).</p>
 *
 * @param job      the opportunity the leads are for (company/title give outreach its hook)
 * @param contacts the suggested leads (may be empty if the agent found nothing solid)
 */
public record ContactsEnrichedEvent(
        String eventId,
        String jobKey,
        Instant occurredAt,
        Job job,
        List<Contact> contacts
) implements JobSearchEvent {

    public static ContactsEnrichedEvent of(Job job, List<Contact> contacts, Instant occurredAt) {
        return new ContactsEnrichedEvent(UUID.randomUUID().toString(), job.jobKey(), occurredAt, job, contacts);
    }
}
