package com.nkomalwar.jobsearch.tracker;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.JobSource;
import com.nkomalwar.jobsearch.tracker.domain.ApplicationEntity;
import com.nkomalwar.jobsearch.tracker.domain.ArtifactEntity;
import com.nkomalwar.jobsearch.tracker.repository.ArtifactRepository;
import com.nkomalwar.jobsearch.tracker.service.DigestService;
import com.nkomalwar.jobsearch.tracker.service.JobQueryService;
import com.nkomalwar.jobsearch.tracker.service.ReviewService;
import com.nkomalwar.jobsearch.tracker.service.TrackerService;
import com.nkomalwar.jobsearch.tracker.web.dto.JobView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end tracker flow against a real Postgres: ingest the three events in order, query the
 * read model, run a human review action, and render the digest. This proves the M3 spine —
 * write side, read side, review side, and digest — all agree on the same persisted graph.
 */
@SpringBootTest
@Transactional   // each test rolls back so the two methods don't collide on the same jobKey
class TrackerFlowIntegrationTest extends AbstractPostgresTest {

    @Autowired TrackerService tracker;
    @Autowired JobQueryService jobQuery;
    @Autowired ReviewService review;
    @Autowired DigestService digest;
    @Autowired ArtifactRepository artifacts;

    private static Job job() {
        return new Job(JobSource.GREENHOUSE, "1234", "Stripe", "Principal Backend Engineer",
                "Dubai, UAE", "https://boards.greenhouse.io/stripe/jobs/1234",
                "Design distributed payment systems.", Instant.parse("2026-07-20T00:00:00Z"));
    }

    private static AnalysisResult analysis() {
        return new AnalysisResult(88, 82, 75, List.of("Rust"), AnalysisResult.Priority.HIGH,
                "Strong distributed-systems match at the right seniority.");
    }

    @Test
    void ingestQueryReviewAndDigest() {
        Job job = job();
        String key = job.jobKey();

        // 1. discovery → analysis → resume drafts, in order
        tracker.ingestDiscovered(job);
        tracker.ingestAnalyzed(job, analysis());
        tracker.ingestDrafted(key, "# Resume\nExperienced engineer.", "# Cover Letter\nDear team,");

        // 2. read model reflects the full graph
        JobView view = jobQuery.jobByKey(key).orElseThrow();
        assertThat(view.company()).isEqualTo("Stripe");
        assertThat(view.stage()).isEqualTo("DRAFT_READY");
        assertThat(view.analysis()).isNotNull();
        assertThat(view.analysis().overallScore()).isEqualTo(analysis().overallScore());
        assertThat(view.analysis().missingSkills()).containsExactly("Rust");
        assertThat(view.artifacts()).hasSize(2);

        // 3. it ranks in the top jobs and shows as a pending draft
        assertThat(jobQuery.topJobs(0, 10)).extracting(JobView::jobKey).contains(key);
        List<JobView.ArtifactView> drafts = jobQuery.pendingDrafts();
        assertThat(drafts).hasSize(2).allSatisfy(d -> assertThat(d.status()).isEqualTo("DRAFT"));

        // 4. human review: approve the resume artifact
        Long resumeId = artifacts.findByJobId(view.id()).stream()
                .filter(a -> a.getKind() == ArtifactEntity.Kind.RESUME)
                .findFirst().orElseThrow().getId();
        ArtifactEntity approved = review.approveArtifact(resumeId);
        assertThat(approved.getStatus()).isEqualTo(ArtifactEntity.Status.APPROVED);
        assertThat(jobQuery.pendingDrafts()).hasSize(1);   // resume no longer pending

        // 5. stage transition to APPLIED
        ApplicationEntity app = review.transitionStage(key, ApplicationEntity.Stage.APPLIED);
        assertThat(app.getStage()).isEqualTo(ApplicationEntity.Stage.APPLIED);

        // 6. digest renders the opportunity and reflects the remaining pending draft
        String markdown = digest.renderMarkdown();
        assertThat(markdown).contains("Principal Backend Engineer", "Stripe");
        assertThat(markdown).contains("Drafts awaiting review");
    }

    @Test
    void idempotentRedeliveryDoesNotDuplicate() {
        Job job = job();
        tracker.ingestDiscovered(job);
        tracker.ingestDiscovered(job);   // at-least-once redelivery
        tracker.ingestAnalyzed(job, analysis());
        tracker.ingestAnalyzed(job, analysis());

        JobView view = jobQuery.jobByKey(job.jobKey()).orElseThrow();
        assertThat(view.analysis()).isNotNull();
        // only one job row, one analysis — no duplicates from replay
        assertThat(jobQuery.topJobs(0, 10)).filteredOn(j -> j.jobKey().equals(job.jobKey())).hasSize(1);
    }
}
