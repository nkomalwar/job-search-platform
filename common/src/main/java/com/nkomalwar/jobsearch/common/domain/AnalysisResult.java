package com.nkomalwar.jobsearch.common.domain;

import java.util.List;

/**
 * The Job Analysis Agent's structured verdict on a single opportunity.
 *
 * <p>This is exactly the shape the LLM is asked to produce (Spring AI structured output),
 * so keep it flat and self-describing — field names double as prompt hints. Scores are
 * 0–100 to keep them intuitive on the UI's analysis panel.</p>
 *
 * @param resumeFitScore        how well the candidate's resume matches the role (0–100)
 * @param seniorityFitScore     alignment of role level with target seniority (0–100)
 * @param relocationLikelihood  likelihood the role supports the desired visa/relocation (0–100)
 * @param missingSkills         skills the JD wants that the candidate lacks or under-emphasizes
 * @param priority              overall priority bucket for the daily action list
 * @param rationale             one short paragraph explaining the scores (shown to the human)
 */
public record AnalysisResult(
        int resumeFitScore,
        int seniorityFitScore,
        int relocationLikelihood,
        List<String> missingSkills,
        Priority priority,
        String rationale
) {

    /** Overall priority bucket used to rank the daily digest / action list. */
    public enum Priority {
        HIGH,
        MEDIUM,
        LOW,
        SKIP
    }

    /**
     * A single blended score (0–100) used for thresholding downstream — e.g. the resume
     * agent only drafts for jobs above a configured cutoff. Weighted toward resume and
     * seniority fit, with relocation as a modifier.
     */
    public int overallScore() {
        return Math.round(resumeFitScore * 0.45f
                + seniorityFitScore * 0.35f
                + relocationLikelihood * 0.20f);
    }
}
