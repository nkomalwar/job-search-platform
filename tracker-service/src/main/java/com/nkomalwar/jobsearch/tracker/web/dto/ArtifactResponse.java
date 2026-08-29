package com.nkomalwar.jobsearch.tracker.web.dto;

import com.nkomalwar.jobsearch.tracker.domain.ArtifactEntity;

import java.time.Instant;

/**
 * REST response shape for a single artifact after a review action. Mirrors
 * {@link JobView.ArtifactView} but is returned by the mutation endpoints so the SPA can
 * update its local cache without a re-query.
 */
public record ArtifactResponse(
        Long id,
        Long jobId,
        String kind,
        int version,
        String content,
        String status,
        Instant updatedAt
) {

    public static ArtifactResponse from(ArtifactEntity a) {
        return new ArtifactResponse(
                a.getId(),
                a.getJob() == null ? null : a.getJob().getId(),
                a.getKind().name(),
                a.getVersion(),
                a.getContent(),
                a.getStatus().name(),
                a.getUpdatedAt());
    }
}
