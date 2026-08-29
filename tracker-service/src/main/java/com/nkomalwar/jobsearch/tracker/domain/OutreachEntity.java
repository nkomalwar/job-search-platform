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
 * A drafted outreach message for one of a job's leads, produced by the Networking agent. Maps to
 * the {@code outreach} table (Flyway V4). Many per job; re-derived wholesale on each
 * {@code outreach.drafted} (the tracker deletes the job's existing drafts and re-inserts, so
 * at-least-once redelivery stays idempotent). Human-in-the-loop: a draft to personalize and
 * send, never auto-sent.
 */
@Entity
@Table(name = "outreach")
public class OutreachEntity {

    /** Which channel the draft is written for — mirrors {@code OutreachMessage.Channel}. */
    public enum Channel {
        LINKEDIN,
        EMAIL
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private JobEntity job;

    @Column(name = "contact_name", nullable = false)
    private String contactName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Channel channel;

    @Column(columnDefinition = "text")
    private String subject;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected OutreachEntity() {
    }

    public OutreachEntity(String contactName, Channel channel, String subject, String body) {
        this.contactName = contactName;
        this.channel = channel;
        this.subject = subject;
        this.body = body;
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

    public String getContactName() {
        return contactName;
    }

    public Channel getChannel() {
        return channel;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
