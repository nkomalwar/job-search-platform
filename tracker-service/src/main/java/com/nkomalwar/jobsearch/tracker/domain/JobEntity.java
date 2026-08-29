package com.nkomalwar.jobsearch.tracker.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A discovered opportunity — the aggregate root of the CRM. Maps to the {@code job} table
 * (schema owned by Flyway V1). The natural key ({@code source} + {@code externalId}) and
 * derived {@code jobKey} are both unique, enforcing dedup at the DB layer.
 */
@Entity
@Table(name = "job")
public class JobEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String source;

    @Column(name = "external_id", nullable = false)
    private String externalId;

    @Column(name = "job_key", nullable = false, unique = true)
    private String jobKey;

    @Column(name = "company_name", nullable = false)
    private String companyName;

    @Column(nullable = false)
    private String title;

    private String location;

    @Column(name = "absolute_url")
    private String absoluteUrl;

    @Column(columnDefinition = "text")
    private String description;

    @Column(name = "source_updated_at")
    private Instant sourceUpdatedAt;

    @Column(name = "discovered_at", nullable = false)
    private Instant discoveredAt = Instant.now();

    @OneToOne(mappedBy = "job", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private AnalysisEntity analysis;

    @OneToOne(mappedBy = "job", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private ApplicationEntity application;

    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<ArtifactEntity> artifacts = new ArrayList<>();

    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<ContactEntity> contacts = new ArrayList<>();

    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<OutreachEntity> outreach = new ArrayList<>();

    protected JobEntity() {
    }

    public JobEntity(String source, String externalId, String jobKey, String companyName,
                     String title, String location, String absoluteUrl, String description,
                     Instant sourceUpdatedAt) {
        this.source = source;
        this.externalId = externalId;
        this.jobKey = jobKey;
        this.companyName = companyName;
        this.title = title;
        this.location = location;
        this.absoluteUrl = absoluteUrl;
        this.description = description;
        this.sourceUpdatedAt = sourceUpdatedAt;
    }

    public Long getId() {
        return id;
    }

    public String getSource() {
        return source;
    }

    public String getExternalId() {
        return externalId;
    }

    public String getJobKey() {
        return jobKey;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getTitle() {
        return title;
    }

    public String getLocation() {
        return location;
    }

    public String getAbsoluteUrl() {
        return absoluteUrl;
    }

    public String getDescription() {
        return description;
    }

    public Instant getSourceUpdatedAt() {
        return sourceUpdatedAt;
    }

    public Instant getDiscoveredAt() {
        return discoveredAt;
    }

    public AnalysisEntity getAnalysis() {
        return analysis;
    }

    public void setAnalysis(AnalysisEntity analysis) {
        this.analysis = analysis;
    }

    public ApplicationEntity getApplication() {
        return application;
    }

    public void setApplication(ApplicationEntity application) {
        this.application = application;
    }

    public List<ArtifactEntity> getArtifacts() {
        return artifacts;
    }

    public void addArtifact(ArtifactEntity artifact) {
        artifact.setJob(this);
        this.artifacts.add(artifact);
    }

    public List<ContactEntity> getContacts() {
        return contacts;
    }

    public void addContact(ContactEntity contact) {
        contact.setJob(this);
        this.contacts.add(contact);
    }

    /** Drop all current leads — used before re-inserting on a fresh contacts.enriched. */
    public void clearContacts() {
        this.contacts.clear();
    }

    public List<OutreachEntity> getOutreach() {
        return outreach;
    }

    public void addOutreach(OutreachEntity message) {
        message.setJob(this);
        this.outreach.add(message);
    }

    /** Drop all current outreach drafts — used before re-inserting on a fresh outreach.drafted. */
    public void clearOutreach() {
        this.outreach.clear();
    }
}
