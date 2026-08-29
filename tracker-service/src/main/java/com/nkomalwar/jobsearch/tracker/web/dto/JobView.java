package com.nkomalwar.jobsearch.tracker.web.dto;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nkomalwar.jobsearch.tracker.domain.AnalysisEntity;
import com.nkomalwar.jobsearch.tracker.domain.ApplicationEntity;
import com.nkomalwar.jobsearch.tracker.domain.ArtifactEntity;
import com.nkomalwar.jobsearch.tracker.domain.ContactEntity;
import com.nkomalwar.jobsearch.tracker.domain.JobEntity;
import com.nkomalwar.jobsearch.tracker.domain.OutreachEntity;

import java.time.Instant;
import java.util.List;

/**
 * The read-model shape returned by the API — a job with its nested analysis, artifacts, and
 * application stage. Backs both the GraphQL {@code jobs} query and REST responses for the
 * M5 UI, so the front-end has one consistent contract.
 */
public record JobView(
        Long id,
        String jobKey,
        String company,
        String title,
        String location,
        String absoluteUrl,
        String description,
        Instant discoveredAt,
        AnalysisView analysis,
        String stage,
        List<ArtifactView> artifacts,
        List<ContactView> contacts,
        List<OutreachView> outreach
) {

    public record AnalysisView(
            int resumeFitScore,
            int seniorityFitScore,
            int relocationLikelihood,
            int overallScore,
            String priority,
            List<String> missingSkills,
            String rationale
    ) {
    }

    public record ArtifactView(
            Long id,
            String kind,
            int version,
            String content,
            String status,
            Instant updatedAt
    ) {
    }

    /** A recruiter / hiring-manager lead suggested by the Recruiter Intel agent. */
    public record ContactView(
            Long id,
            String name,
            String role,
            String linkedinUrl,
            String email,
            int confidence,
            String source
    ) {
    }

    /** A drafted outreach message suggested by the Networking agent (human reviews + sends). */
    public record OutreachView(
            Long id,
            String contactName,
            String channel,
            String subject,
            String body
    ) {
    }

    /** Map a JPA entity graph into the view. {@code mapper} parses the stored missingSkills JSON. */
    public static JobView from(JobEntity job, ObjectMapper mapper) {
        AnalysisEntity a = job.getAnalysis();
        AnalysisView analysisView = a == null ? null : new AnalysisView(
                a.getResumeFitScore(), a.getSeniorityFitScore(), a.getRelocationLikelihood(),
                a.getOverallScore(), a.getPriority().name(),
                parseSkills(a.getMissingSkills(), mapper), a.getRationale());

        ApplicationEntity app = job.getApplication();
        String stage = app == null ? ApplicationEntity.Stage.DISCOVERED.name() : app.getStage().name();

        List<ArtifactView> artifactViews = job.getArtifacts().stream()
                .map(art -> new ArtifactView(art.getId(), art.getKind().name(), art.getVersion(),
                        art.getContent(), art.getStatus().name(), art.getUpdatedAt()))
                .toList();

        List<ContactView> contactViews = job.getContacts().stream()
                .sorted(java.util.Comparator.comparingInt(ContactEntity::getConfidence).reversed())
                .map(c -> new ContactView(c.getId(), c.getName(), c.getRole(), c.getLinkedinUrl(),
                        c.getEmail(), c.getConfidence(), c.getSource()))
                .toList();

        List<OutreachView> outreachViews = job.getOutreach().stream()
                .map(o -> new OutreachView(o.getId(), o.getContactName(), o.getChannel().name(),
                        o.getSubject(), o.getBody()))
                .toList();

        return new JobView(job.getId(), job.getJobKey(), job.getCompanyName(), job.getTitle(),
                job.getLocation(), job.getAbsoluteUrl(), job.getDescription(), job.getDiscoveredAt(),
                analysisView, stage, artifactViews, contactViews, outreachViews);
    }

    private static List<String> parseSkills(String json, ObjectMapper mapper) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return mapper.readValue(json, mapper.getTypeFactory()
                    .constructCollectionType(List.class, String.class));
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }
}
