package com.nkomalwar.jobsearch.tracker.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nkomalwar.jobsearch.tracker.domain.ArtifactEntity;
import com.nkomalwar.jobsearch.tracker.repository.ArtifactRepository;
import com.nkomalwar.jobsearch.tracker.repository.JobRepository;
import com.nkomalwar.jobsearch.tracker.web.dto.JobView;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Read side of the tracker. Assembles {@link JobView} read-models for the API. Kept
 * separate from {@link TrackerService} (the write side) so queries stay read-only and the
 * two concerns don't tangle.
 */
@Service
public class JobQueryService {

    private final JobRepository jobs;
    private final ArtifactRepository artifacts;
    private final ObjectMapper objectMapper;

    public JobQueryService(JobRepository jobs, ArtifactRepository artifacts, ObjectMapper objectMapper) {
        this.jobs = jobs;
        this.artifacts = artifacts;
        this.objectMapper = objectMapper;
    }

    /** Paginated jobs ranked by fit score — backs the digest/home and pipeline views. */
    @Transactional(readOnly = true)
    public List<JobView> topJobs(int page, int size) {
        return jobs.findAllRankedByScore(PageRequest.of(page, size)).stream()
                .map(j -> JobView.from(j, objectMapper))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<JobView> jobByKey(String jobKey) {
        return jobs.findByJobKey(jobKey).map(j -> JobView.from(j, objectMapper));
    }

    /** Draft artifacts awaiting human review — the core of the review cockpit. */
    @Transactional(readOnly = true)
    public List<JobView.ArtifactView> pendingDrafts() {
        return artifacts.findByStatus(ArtifactEntity.Status.DRAFT).stream()
                .map(a -> new JobView.ArtifactView(a.getId(), a.getKind().name(), a.getVersion(),
                        a.getContent(), a.getStatus().name(), a.getUpdatedAt()))
                .toList();
    }
}
