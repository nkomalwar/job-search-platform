package com.nkomalwar.jobsearch.tracker.domain;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** Persisted analysis for a job (one per job — latest wins). Maps to the {@code analysis} table. */
@Entity
@Table(name = "analysis")
public class AnalysisEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = jakarta.persistence.FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false, unique = true)
    private JobEntity job;

    @Column(name = "resume_fit_score", nullable = false)
    private int resumeFitScore;

    @Column(name = "seniority_fit_score", nullable = false)
    private int seniorityFitScore;

    @Column(name = "relocation_likelihood", nullable = false)
    private int relocationLikelihood;

    @Column(name = "overall_score", nullable = false)
    private int overallScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AnalysisResult.Priority priority;

    /** JSON array of strings (kept as text; small and read-mostly). */
    @Column(name = "missing_skills", columnDefinition = "text")
    private String missingSkills;

    @Column(columnDefinition = "text")
    private String rationale;

    @Column(name = "analyzed_at", nullable = false)
    private Instant analyzedAt = Instant.now();

    protected AnalysisEntity() {
    }

    public AnalysisEntity(JobEntity job, int resumeFitScore, int seniorityFitScore,
                          int relocationLikelihood, int overallScore, AnalysisResult.Priority priority,
                          String missingSkills, String rationale) {
        this.job = job;
        this.resumeFitScore = resumeFitScore;
        this.seniorityFitScore = seniorityFitScore;
        this.relocationLikelihood = relocationLikelihood;
        this.overallScore = overallScore;
        this.priority = priority;
        this.missingSkills = missingSkills;
        this.rationale = rationale;
    }

    public Long getId() {
        return id;
    }

    public JobEntity getJob() {
        return job;
    }

    public int getResumeFitScore() {
        return resumeFitScore;
    }

    public int getSeniorityFitScore() {
        return seniorityFitScore;
    }

    public int getRelocationLikelihood() {
        return relocationLikelihood;
    }

    public int getOverallScore() {
        return overallScore;
    }

    public AnalysisResult.Priority getPriority() {
        return priority;
    }

    public String getMissingSkills() {
        return missingSkills;
    }

    public String getRationale() {
        return rationale;
    }

    public Instant getAnalyzedAt() {
        return analyzedAt;
    }

    /**
     * Overwrite the scores/verdict in place with a fresh analysis. Used on re-analysis so we
     * update the existing row rather than insert a second one (the {@code job_id} is unique,
     * and orphan-removal would otherwise insert-before-delete and trip the constraint).
     */
    public void update(int resumeFitScore, int seniorityFitScore, int relocationLikelihood,
                       int overallScore, AnalysisResult.Priority priority,
                       String missingSkills, String rationale) {
        this.resumeFitScore = resumeFitScore;
        this.seniorityFitScore = seniorityFitScore;
        this.relocationLikelihood = relocationLikelihood;
        this.overallScore = overallScore;
        this.priority = priority;
        this.missingSkills = missingSkills;
        this.rationale = rationale;
        this.analyzedAt = Instant.now();
    }
}
