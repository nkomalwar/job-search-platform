package com.nkomalwar.jobsearch.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A drafted document (resume or cover letter) for a job. Maps to the {@code artifact}
 * table. Versioned per (job, kind); advances through the review lifecycle via explicit API
 * action only — the resume agent always creates it as {@link Status#DRAFT}.
 */
@Entity
@Table(name = "artifact")
public class ArtifactEntity {

    /** What kind of document this is. */
    public enum Kind {
        RESUME,
        COVER_LETTER
    }

    /** Human-in-the-loop review lifecycle. Nothing leaves DRAFT/APPROVED automatically. */
    public enum Status {
        DRAFT,
        APPROVED,
        SENT,
        REJECTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private JobEntity job;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Kind kind;

    @Column(nullable = false)
    private int version = 1;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.DRAFT;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected ArtifactEntity() {
    }

    public ArtifactEntity(Kind kind, int version, String content) {
        this.kind = kind;
        this.version = version;
        this.content = content;
    }

    public Long getId() {
        return id;
    }

    public JobEntity getJob() {
        return job;
    }

    void setJob(JobEntity job) {
        this.job = job;
    }

    public Kind getKind() {
        return kind;
    }

    public int getVersion() {
        return version;
    }

    public String getContent() {
        return content;
    }

    public Status getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /** Replace the draft content (human edit), bumping the updated timestamp. */
    public void updateContent(String content) {
        this.content = content;
        this.updatedAt = Instant.now();
    }

    /** Transition status via explicit review action. */
    public void transitionTo(Status status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }
}
