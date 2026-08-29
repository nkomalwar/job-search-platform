package com.nkomalwar.jobsearch.tracker.domain;

import com.nkomalwar.jobsearch.common.domain.MarketSignal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * A persisted market signal for one posting — the read model behind the Market Intel analytics.
 * Maps to the {@code market_signal} table (Flyway V5).
 *
 * <p>Deliberately <b>standalone</b>: keyed by {@code jobKey} rather than a foreign key to
 * {@code job}, so market analytics are decoupled from the opportunity graph (they aggregate across
 * many postings, candidate-agnostic). Deduped on {@code jobKey} so at-least-once redelivery of
 * {@code market.signal} replaces the row rather than duplicating it.</p>
 */
@Entity
@Table(name = "market_signal")
public class MarketSignalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_key", nullable = false, unique = true)
    private String jobKey;

    private String company;

    private String title;

    /** JSON array of normalized tech names (kept as text; small and read-mostly). */
    @Column(nullable = false, columnDefinition = "text")
    private String technologies;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MarketSignal.Seniority seniority;

    @Enumerated(EnumType.STRING)
    @Column(name = "remote_policy", nullable = false)
    private MarketSignal.RemotePolicy remotePolicy;

    @Column(name = "compensation_min")
    private Integer compensationMin;

    @Column(name = "compensation_max")
    private Integer compensationMax;

    @Column(name = "compensation_currency")
    private String compensationCurrency;

    @Column(columnDefinition = "text")
    private String summary;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected MarketSignalEntity() {
    }

    public MarketSignalEntity(String jobKey, String company, String title, String technologies,
                              MarketSignal.Seniority seniority, MarketSignal.RemotePolicy remotePolicy,
                              Integer compensationMin, Integer compensationMax,
                              String compensationCurrency, String summary, Instant occurredAt) {
        this.jobKey = jobKey;
        this.company = company;
        this.title = title;
        this.technologies = technologies;
        this.seniority = seniority;
        this.remotePolicy = remotePolicy;
        this.compensationMin = compensationMin;
        this.compensationMax = compensationMax;
        this.compensationCurrency = compensationCurrency;
        this.summary = summary;
        this.occurredAt = occurredAt;
    }

    /** Overwrite in place on redelivery — the {@code job_key} is unique, so we update, not insert. */
    public void update(String company, String title, String technologies,
                       MarketSignal.Seniority seniority, MarketSignal.RemotePolicy remotePolicy,
                       Integer compensationMin, Integer compensationMax,
                       String compensationCurrency, String summary, Instant occurredAt) {
        this.company = company;
        this.title = title;
        this.technologies = technologies;
        this.seniority = seniority;
        this.remotePolicy = remotePolicy;
        this.compensationMin = compensationMin;
        this.compensationMax = compensationMax;
        this.compensationCurrency = compensationCurrency;
        this.summary = summary;
        this.occurredAt = occurredAt;
    }

    public Long getId() {
        return id;
    }

    public String getJobKey() {
        return jobKey;
    }

    public String getCompany() {
        return company;
    }

    public String getTitle() {
        return title;
    }

    public String getTechnologies() {
        return technologies;
    }

    public MarketSignal.Seniority getSeniority() {
        return seniority;
    }

    public MarketSignal.RemotePolicy getRemotePolicy() {
        return remotePolicy;
    }

    public Integer getCompensationMin() {
        return compensationMin;
    }

    public Integer getCompensationMax() {
        return compensationMax;
    }

    public String getCompensationCurrency() {
        return compensationCurrency;
    }

    public String getSummary() {
        return summary;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
