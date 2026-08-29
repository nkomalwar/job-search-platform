package com.nkomalwar.jobsearch.tracker.service;

import com.nkomalwar.jobsearch.tracker.domain.ApplicationEntity;
import com.nkomalwar.jobsearch.tracker.domain.ArtifactEntity;
import com.nkomalwar.jobsearch.tracker.repository.ArtifactRepository;
import com.nkomalwar.jobsearch.tracker.repository.JobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

/**
 * The human-in-the-loop write actions: approve / edit / reject a drafted artifact, and move
 * an application through the pipeline. These are the only ways an artifact leaves DRAFT or a
 * stage changes by human decision — nothing here is triggered automatically.
 */
@Service
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);

    private final ArtifactRepository artifacts;
    private final JobRepository jobs;

    public ReviewService(ArtifactRepository artifacts, JobRepository jobs) {
        this.artifacts = artifacts;
        this.jobs = jobs;
    }

    @Transactional
    public ArtifactEntity approveArtifact(Long artifactId) {
        ArtifactEntity artifact = getArtifact(artifactId);
        artifact.transitionTo(ArtifactEntity.Status.APPROVED);
        log.info("[tracker] artifact {} approved", artifactId);
        return artifacts.save(artifact);
    }

    @Transactional
    public ArtifactEntity rejectArtifact(Long artifactId) {
        ArtifactEntity artifact = getArtifact(artifactId);
        artifact.transitionTo(ArtifactEntity.Status.REJECTED);
        log.info("[tracker] artifact {} rejected", artifactId);
        return artifacts.save(artifact);
    }

    @Transactional
    public ArtifactEntity editArtifact(Long artifactId, String content) {
        ArtifactEntity artifact = getArtifact(artifactId);
        artifact.updateContent(content);
        log.info("[tracker] artifact {} edited ({} chars)", artifactId, content.length());
        return artifacts.save(artifact);
    }

    @Transactional
    public ApplicationEntity transitionStage(String jobKey, ApplicationEntity.Stage stage) {
        ApplicationEntity application = jobs.findByJobKey(jobKey)
                .map(job -> job.getApplication())
                .orElseThrow(() -> new NoSuchElementException("No application for jobKey " + jobKey));
        application.setStage(stage);
        log.info("[tracker] jobKey={} moved to stage {}", jobKey, stage);
        return application;
    }

    private ArtifactEntity getArtifact(Long artifactId) {
        return artifacts.findById(artifactId)
                .orElseThrow(() -> new NoSuchElementException("No artifact " + artifactId));
    }
}
