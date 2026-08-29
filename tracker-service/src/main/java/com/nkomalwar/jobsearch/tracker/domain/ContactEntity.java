package com.nkomalwar.jobsearch.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A recruiter / hiring-manager lead suggested for a job by the Recruiter Intel agent. Maps to
 * the {@code contact} table ({@code confidence}/{@code source} added in Flyway V3). Many per
 * job; re-derived wholesale on each {@code contacts.enriched} (the tracker deletes the job's
 * existing leads and re-inserts, so at-least-once redelivery stays idempotent).
 */
@Entity
@Table(name = "contact")
public class ContactEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private JobEntity job;

    @Column(nullable = false)
    private String name;

    private String role;

    @Column(name = "linkedin_url", columnDefinition = "text")
    private String linkedinUrl;

    private String email;

    @Column(nullable = false)
    private int confidence;

    @Column(columnDefinition = "text")
    private String source;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected ContactEntity() {
    }

    public ContactEntity(String name, String role, String linkedinUrl, String email,
                         int confidence, String source) {
        this.name = name;
        this.role = role;
        this.linkedinUrl = linkedinUrl;
        this.email = email;
        this.confidence = confidence;
        this.source = source;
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

    public String getName() {
        return name;
    }

    public String getRole() {
        return role;
    }

    public String getLinkedinUrl() {
        return linkedinUrl;
    }

    public String getEmail() {
        return email;
    }

    public int getConfidence() {
        return confidence;
    }

    public String getSource() {
        return source;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
