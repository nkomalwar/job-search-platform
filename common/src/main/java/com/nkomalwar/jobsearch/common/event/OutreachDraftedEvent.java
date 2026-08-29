package com.nkomalwar.jobsearch.common.event;

import com.nkomalwar.jobsearch.common.domain.OutreachMessage;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Emitted by the Networking Agent after drafting outreach messages for an opportunity's
 * suggested leads.
 *
 * <p>Published to {@code outreach.drafted}. Consumed by the Tracker, which persists the drafts
 * against the opportunity for human review. Like {@link ResumeDraftedEvent} and
 * {@link ContactsEnrichedEvent}, the messages ride inline (small; each service owns its
 * datastore). Human-in-the-loop: the drafts are suggestions the human personalizes and sends —
 * nothing is auto-sent.</p>
 *
 * @param messages the drafted outreach messages (may be empty if there were no leads)
 */
public record OutreachDraftedEvent(
        String eventId,
        String jobKey,
        Instant occurredAt,
        List<OutreachMessage> messages
) implements JobSearchEvent {

    public static OutreachDraftedEvent of(String jobKey, List<OutreachMessage> messages, Instant occurredAt) {
        return new OutreachDraftedEvent(UUID.randomUUID().toString(), jobKey, occurredAt, messages);
    }
}
