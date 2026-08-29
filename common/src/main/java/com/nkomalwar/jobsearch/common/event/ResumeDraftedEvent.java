package com.nkomalwar.jobsearch.common.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Emitted by the Resume Agent once a tailored resume + cover letter draft exists.
 *
 * <p>Published to {@code resume.drafted}. Consumed by the Tracker, which persists the draft
 * artifacts against the opportunity in {@code DRAFT} status for human review.</p>
 *
 * <p>The draft Markdown is carried inline rather than written to the tracker's DB directly:
 * each service owns its own datastore (no cross-service DB writes), so the resume agent
 * emits the content and the tracker persists it. Draft text is small (a page or two of
 * Markdown), well within Kafka message limits.</p>
 *
 * @param resumeMarkdown      the tailored resume draft
 * @param coverLetterMarkdown the tailored cover-letter draft
 */
public record ResumeDraftedEvent(
        String eventId,
        String jobKey,
        Instant occurredAt,
        String resumeMarkdown,
        String coverLetterMarkdown
) implements JobSearchEvent {

    public static ResumeDraftedEvent of(String jobKey,
                                        String resumeMarkdown,
                                        String coverLetterMarkdown,
                                        Instant occurredAt) {
        return new ResumeDraftedEvent(
                UUID.randomUUID().toString(), jobKey, occurredAt, resumeMarkdown, coverLetterMarkdown);
    }
}
