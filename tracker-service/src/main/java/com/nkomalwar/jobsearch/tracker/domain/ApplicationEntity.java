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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * The CRM pipeline row for a job — its stage and follow-up schedule. One per job. Maps to
 * the {@code application} table. Stages correspond to the M5 Kanban columns; transitions
 * happen via explicit API action (or automatically as events arrive, up to DRAFT_READY).
 */
@Entity
@Table(name = "application")
public class ApplicationEntity {

    /** Pipeline stages = Kanban columns in the M5 UI. */
    public enum Stage {
        DISCOVERED,
        ANALYZED,
        DRAFT_READY,
        APPLIED,
        INTERVIEW,
        OFFER,
        REJECTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false, unique = true)
    private JobEntity job;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Stage stage = Stage.DISCOVERED;

    @Column(name = "next_follow_up_at")
    private Instant nextFollowUpAt;

    @Column(columnDefinition = "text")
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected ApplicationEntity() {
    }

    public ApplicationEntity(JobEntity job, Stage stage) {
        this.job = job;
        this.stage = stage;
    }

    public Long getId() {
        return id;
    }

    public JobEntity getJob() {
        return job;
    }

    public Stage getStage() {
        return stage;
    }

    public Instant getNextFollowUpAt() {
        return nextFollowUpAt;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Advance the stage, but never regress an already-progressed application. Events arrive
     * asynchronously (analyzed may land after a human already marked APPLIED), so automatic
     * transitions only move forward through the early stages.
     */
    public void advanceTo(Stage target) {
        if (target.ordinal() > this.stage.ordinal()) {
            this.stage = target;
            this.updatedAt = Instant.now();
        }
    }

    /** Explicit stage set from a UI action (may move in any direction, e.g. to REJECTED). */
    public void setStage(Stage stage) {
        this.stage = stage;
        this.updatedAt = Instant.now();
    }

    public void setNextFollowUpAt(Instant nextFollowUpAt) {
        this.nextFollowUpAt = nextFollowUpAt;
        this.updatedAt = Instant.now();
    }

    public void setNotes(String notes) {
        this.notes = notes;
        this.updatedAt = Instant.now();
    }
}
