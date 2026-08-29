package com.nkomalwar.jobsearch.tracker.web.dto;

import com.nkomalwar.jobsearch.tracker.domain.ApplicationEntity;

import java.time.Instant;

/**
 * REST response for an application after a stage transition — the payload the Kanban board
 * uses to reconcile a dragged card.
 */
public record StageResponse(
        Long id,
        String jobKey,
        String stage,
        Instant updatedAt
) {

    public static StageResponse from(ApplicationEntity app) {
        return new StageResponse(
                app.getId(),
                app.getJob() == null ? null : app.getJob().getJobKey(),
                app.getStage().name(),
                app.getUpdatedAt());
    }
}
