package com.nkomalwar.jobsearch.tracker.web;

import com.nkomalwar.jobsearch.tracker.domain.ApplicationEntity;
import com.nkomalwar.jobsearch.tracker.service.ReviewService;
import com.nkomalwar.jobsearch.tracker.web.dto.ArtifactResponse;
import com.nkomalwar.jobsearch.tracker.web.dto.StageResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The human-in-the-loop write surface: approve / reject / edit a drafted artifact, and move an
 * application through the pipeline. These are the only actions that take an artifact out of
 * DRAFT or change a stage by human decision — nothing here fires automatically. REST (not
 * GraphQL) because they're simple, side-effecting commands the SPA invokes on a button click.
 */
@RestController
@RequestMapping("/api")
public class ReviewController {

    private final ReviewService review;

    public ReviewController(ReviewService review) {
        this.review = review;
    }

    @PostMapping("/artifacts/{id}/approve")
    public ArtifactResponse approve(@PathVariable Long id) {
        return ArtifactResponse.from(review.approveArtifact(id));
    }

    @PostMapping("/artifacts/{id}/reject")
    public ArtifactResponse reject(@PathVariable Long id) {
        return ArtifactResponse.from(review.rejectArtifact(id));
    }

    @PostMapping("/artifacts/{id}/edit")
    public ArtifactResponse edit(@PathVariable Long id, @RequestBody EditRequest body) {
        return ArtifactResponse.from(review.editArtifact(id, body.content()));
    }

    @PostMapping("/jobs/{jobKey}/stage")
    public StageResponse transitionStage(@PathVariable String jobKey, @RequestBody StageRequest body) {
        ApplicationEntity.Stage stage = ApplicationEntity.Stage.valueOf(body.stage());
        return StageResponse.from(review.transitionStage(jobKey, stage));
    }

    /** Body for an artifact edit — the full replacement Markdown. */
    public record EditRequest(String content) {
    }

    /** Body for a stage transition — the target stage name (matches {@link ApplicationEntity.Stage}). */
    public record StageRequest(String stage) {
    }
}
