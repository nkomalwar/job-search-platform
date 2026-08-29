package com.nkomalwar.jobsearch.tracker.web;

import com.nkomalwar.jobsearch.tracker.service.JobQueryService;
import com.nkomalwar.jobsearch.tracker.web.dto.JobView;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

import java.util.List;

/**
 * GraphQL read resolvers for the tracker. Backs the M5 SPA's job list, job detail, and
 * review-queue screens. Mutations live in the REST controllers ({@link ReviewController});
 * this surface is read-only.
 *
 * <p>The nested {@code analysis}, {@code artifacts}, and {@code stage} fields are already
 * assembled on the {@link JobView} read-model, so GraphQL resolves them by property access —
 * no per-field {@code @SchemaMapping} or N+1 fetching.</p>
 */
@Controller
public class JobQueryController {

    private final JobQueryService jobQuery;

    public JobQueryController(JobQueryService jobQuery) {
        this.jobQuery = jobQuery;
    }

    @QueryMapping
    public List<JobView> jobs(@Argument int page, @Argument int size) {
        return jobQuery.topJobs(page, size);
    }

    @QueryMapping
    public JobView job(@Argument String jobKey) {
        return jobQuery.jobByKey(jobKey).orElse(null);
    }

    @QueryMapping
    public List<JobView.ArtifactView> pendingDrafts() {
        return jobQuery.pendingDrafts();
    }
}
