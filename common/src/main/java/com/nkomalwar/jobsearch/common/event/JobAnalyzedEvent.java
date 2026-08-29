package com.nkomalwar.jobsearch.common.event;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;

import java.time.Instant;
import java.util.UUID;

/**
 * Emitted by the Job Analysis Agent after scoring an opportunity.
 *
 * <p>Published to {@code jobs.analyzed}. Consumed by the Resume Agent (which drafts only
 * for jobs above a score threshold) and by the Tracker (to persist the analysis).</p>
 */
public record JobAnalyzedEvent(
        String eventId,
        String jobKey,
        Instant occurredAt,
        Job job,
        AnalysisResult analysis
) implements JobSearchEvent {

    public static JobAnalyzedEvent of(Job job, AnalysisResult analysis, Instant occurredAt) {
        return new JobAnalyzedEvent(UUID.randomUUID().toString(), job.jobKey(), occurredAt, job, analysis);
    }
}
