package com.nkomalwar.jobsearch.tracker.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.OutreachMessage;
import com.nkomalwar.jobsearch.tracker.domain.AnalysisEntity;
import com.nkomalwar.jobsearch.tracker.domain.ApplicationEntity;
import com.nkomalwar.jobsearch.tracker.domain.ArtifactEntity;
import com.nkomalwar.jobsearch.tracker.domain.ContactEntity;
import com.nkomalwar.jobsearch.tracker.domain.JobEntity;
import com.nkomalwar.jobsearch.tracker.domain.OutreachEntity;
import com.nkomalwar.jobsearch.tracker.repository.ArtifactRepository;
import com.nkomalwar.jobsearch.tracker.repository.JobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Persists the opportunity graph as events arrive. This is the tracker's write side; every
 * operation is idempotent because events can be redelivered (at-least-once Kafka).
 *
 * <p>Each ingest also advances the application stage forward (never backward), so the CRM
 * pipeline reflects how far an opportunity has progressed.</p>
 */
@Service
public class TrackerService {

    private static final Logger log = LoggerFactory.getLogger(TrackerService.class);

    private final JobRepository jobs;
    private final ArtifactRepository artifacts;
    private final ObjectMapper objectMapper;

    public TrackerService(JobRepository jobs, ArtifactRepository artifacts, ObjectMapper objectMapper) {
        this.jobs = jobs;
        this.artifacts = artifacts;
        this.objectMapper = objectMapper;
    }

    /** Upsert a discovered job by its natural key; create its application row at DISCOVERED. */
    @Transactional
    public void ingestDiscovered(Job job) {
        JobEntity entity = jobs.findByJobKey(job.jobKey()).orElse(null);
        if (entity == null) {
            entity = new JobEntity(
                    job.source().name(), job.externalId(), job.jobKey(), job.company(),
                    job.title(), job.location(), job.absoluteUrl(), job.description(), job.updatedAt());
            entity.setApplication(new ApplicationEntity(entity, ApplicationEntity.Stage.DISCOVERED));
            jobs.save(entity);
            log.info("[tracker] persisted new job jobKey={}", job.jobKey());
        } else {
            log.debug("[tracker] job already known jobKey={}, skipping insert", job.jobKey());
        }
    }

    /** Attach/replace the analysis for a job and advance its stage to ANALYZED. */
    @Transactional
    public void ingestAnalyzed(Job job, AnalysisResult analysis) {
        JobEntity entity = jobs.findByJobKey(job.jobKey()).orElseGet(() -> {
            // Analyzed can arrive before discovered is persisted (races / replays) — backfill.
            JobEntity created = new JobEntity(
                    job.source().name(), job.externalId(), job.jobKey(), job.company(),
                    job.title(), job.location(), job.absoluteUrl(), job.description(), job.updatedAt());
            created.setApplication(new ApplicationEntity(created, ApplicationEntity.Stage.DISCOVERED));
            return jobs.save(created);
        });

        AnalysisEntity existing = entity.getAnalysis();
        if (existing == null) {
            entity.setAnalysis(new AnalysisEntity(
                    entity, analysis.resumeFitScore(), analysis.seniorityFitScore(),
                    analysis.relocationLikelihood(), analysis.overallScore(), analysis.priority(),
                    toJson(analysis.missingSkills()), analysis.rationale()));
        } else {
            // Re-analysis: overwrite in place. The job_id is unique, so replacing the entity
            // would insert-before-delete and violate the constraint (at-least-once redelivery).
            existing.update(analysis.resumeFitScore(), analysis.seniorityFitScore(),
                    analysis.relocationLikelihood(), analysis.overallScore(), analysis.priority(),
                    toJson(analysis.missingSkills()), analysis.rationale());
        }
        entity.getApplication().advanceTo(ApplicationEntity.Stage.ANALYZED);
        jobs.save(entity);
        log.info("[tracker] persisted analysis jobKey={} score={}", job.jobKey(), analysis.overallScore());
    }

    /**
     * Persist drafted resume + cover letter as DRAFT artifacts and advance to DRAFT_READY.
     * Idempotent: if drafts already exist for this job, a new version is appended.
     */
    @Transactional
    public void ingestDrafted(String jobKey, String resumeMarkdown, String coverLetterMarkdown) {
        JobEntity entity = jobs.findByJobKey(jobKey).orElse(null);
        if (entity == null) {
            log.warn("[tracker] resume.drafted for unknown jobKey={}, ignoring", jobKey);
            return;
        }
        int nextResumeVersion = nextVersion(entity, ArtifactEntity.Kind.RESUME);
        int nextCoverVersion = nextVersion(entity, ArtifactEntity.Kind.COVER_LETTER);
        entity.addArtifact(new ArtifactEntity(ArtifactEntity.Kind.RESUME, nextResumeVersion, resumeMarkdown));
        entity.addArtifact(new ArtifactEntity(ArtifactEntity.Kind.COVER_LETTER, nextCoverVersion, coverLetterMarkdown));
        entity.getApplication().advanceTo(ApplicationEntity.Stage.DRAFT_READY);
        jobs.save(entity);
        log.info("[tracker] persisted drafts jobKey={} (resume v{}, cover v{})",
                jobKey, nextResumeVersion, nextCoverVersion);
    }

    /**
     * Replace a job's recruiter/hiring-manager leads with a freshly enriched set. Idempotent:
     * contacts are re-derived wholesale by the recruiter agent, so redelivery (or a re-analysis)
     * clears the existing leads and re-inserts rather than accumulating duplicates. Does not
     * change the pipeline stage — contacts are supplementary, not a milestone in the flow.
     */
    @Transactional
    public void ingestContacts(String jobKey, List<Contact> contacts) {
        JobEntity entity = jobs.findByJobKey(jobKey).orElse(null);
        if (entity == null) {
            log.warn("[tracker] contacts.enriched for unknown jobKey={}, ignoring", jobKey);
            return;
        }
        entity.clearContacts();
        if (contacts != null) {
            for (Contact c : contacts) {
                entity.addContact(new ContactEntity(
                        c.name(), c.title(), c.linkedinUrl(), c.email(), c.confidence(), c.source()));
            }
        }
        jobs.save(entity);
        log.info("[tracker] persisted {} contact(s) jobKey={}",
                contacts == null ? 0 : contacts.size(), jobKey);
    }

    /**
     * Replace a job's outreach drafts with a freshly drafted set. Idempotent: like contacts,
     * outreach is re-derived wholesale by the networking agent, so redelivery clears the existing
     * drafts and re-inserts rather than accumulating duplicates. Does not change the pipeline
     * stage — outreach is supplementary, not a milestone in the flow (the networking agent fans
     * out from contacts.enriched on its own consumer group).
     */
    @Transactional
    public void ingestOutreach(String jobKey, List<OutreachMessage> messages) {
        JobEntity entity = jobs.findByJobKey(jobKey).orElse(null);
        if (entity == null) {
            log.warn("[tracker] outreach.drafted for unknown jobKey={}, ignoring", jobKey);
            return;
        }
        entity.clearOutreach();
        if (messages != null) {
            for (OutreachMessage m : messages) {
                entity.addOutreach(new OutreachEntity(
                        m.contactName(), OutreachEntity.Channel.valueOf(m.channel().name()),
                        m.subject(), m.body()));
            }
        }
        jobs.save(entity);
        log.info("[tracker] persisted {} outreach draft(s) jobKey={}",
                messages == null ? 0 : messages.size(), jobKey);
    }

    private int nextVersion(JobEntity entity, ArtifactEntity.Kind kind) {
        return entity.getArtifacts().stream()
                .filter(a -> a.getKind() == kind)
                .mapToInt(ArtifactEntity::getVersion)
                .max()
                .orElse(0) + 1;
    }

    private String toJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values == null ? List.of() : values);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }
}
