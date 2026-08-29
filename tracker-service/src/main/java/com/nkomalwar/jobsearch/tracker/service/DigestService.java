package com.nkomalwar.jobsearch.tracker.service;

import com.nkomalwar.jobsearch.tracker.web.dto.JobView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Builds the daily digest — the interim human-facing surface until the M5 SPA lands. It's the
 * "what needs my attention today" list: high-scoring jobs worth a look and drafts awaiting
 * review. Rendered as Markdown (the channel the user chose) so it drops straight into email,
 * a note, or a terminal.
 */
@Service
public class DigestService {

    private final JobQueryService jobQuery;
    private final int scoreThreshold;
    private final int maxJobs;

    public DigestService(JobQueryService jobQuery,
                         @Value("${tracker.digest.score-threshold:70}") int scoreThreshold,
                         @Value("${tracker.digest.max-jobs:20}") int maxJobs) {
        this.jobQuery = jobQuery;
        this.scoreThreshold = scoreThreshold;
        this.maxJobs = maxJobs;
    }

    @Transactional(readOnly = true)
    public String renderMarkdown() {
        List<JobView> ranked = jobQuery.topJobs(0, maxJobs);
        List<JobView> highScoring = ranked.stream()
                .filter(j -> j.analysis() != null && j.analysis().overallScore() >= scoreThreshold)
                .toList();
        List<JobView.ArtifactView> drafts = jobQuery.pendingDrafts();

        StringBuilder md = new StringBuilder();
        md.append("# Job Search Digest\n\n");

        md.append("## 🎯 Top opportunities (score ≥ ").append(scoreThreshold).append(")\n\n");
        if (highScoring.isEmpty()) {
            md.append("_No jobs above threshold yet._\n\n");
        } else {
            for (JobView j : highScoring) {
                JobView.AnalysisView a = j.analysis();
                md.append("- **").append(j.title()).append("** at *").append(j.company()).append("*");
                if (j.location() != null && !j.location().isBlank()) {
                    md.append(" — ").append(j.location());
                }
                md.append("  \n");
                md.append("  Score **").append(a.overallScore()).append("**")
                        .append(" (fit ").append(a.resumeFitScore())
                        .append(", seniority ").append(a.seniorityFitScore())
                        .append(", relocation ").append(a.relocationLikelihood()).append(")")
                        .append(" · priority ").append(a.priority())
                        .append(" · stage ").append(j.stage()).append("  \n");
                if (a.missingSkills() != null && !a.missingSkills().isEmpty()) {
                    md.append("  Gaps: ").append(String.join(", ", a.missingSkills())).append("  \n");
                }
                if (j.absoluteUrl() != null) {
                    md.append("  [View posting](").append(j.absoluteUrl()).append(")  \n");
                }
                md.append('\n');
            }
        }

        md.append("## 📝 Drafts awaiting review\n\n");
        if (drafts.isEmpty()) {
            md.append("_Nothing to review right now._\n\n");
        } else {
            for (JobView.ArtifactView d : drafts) {
                md.append("- ").append(d.kind()).append(" v").append(d.version())
                        .append(" (artifact #").append(d.id()).append(") — ")
                        .append(d.status()).append("  \n");
            }
            md.append('\n');
        }

        return md.toString();
    }
}
