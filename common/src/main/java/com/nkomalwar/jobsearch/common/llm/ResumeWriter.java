package com.nkomalwar.jobsearch.common.llm;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;

/**
 * Domain port for the "tailor a resume + cover letter for this role" capability.
 *
 * <p>Mirrors {@link LlmAnalyst}: the resume agent depends on this port, and the Spring AI
 * adapter lives in the resume-agent module. Keeps provider choice a configuration
 * concern.</p>
 */
public interface ResumeWriter {

    /**
     * Produce a tailored resume + cover letter draft for a scored opportunity.
     *
     * @param job      the role to tailor for
     * @param analysis the analysis agent's verdict (used to emphasize fit / address gaps)
     * @param profile  the candidate's master profile / resume
     * @return the drafted artifacts (never auto-sent; always DRAFT for human review)
     */
    ResumeDraft write(Job job, AnalysisResult analysis, CandidateProfile profile);

    /**
     * A tailored draft pair produced by the writer.
     *
     * @param resumeMarkdown      the tailored resume as Markdown
     * @param coverLetterMarkdown the tailored cover letter as Markdown
     */
    record ResumeDraft(String resumeMarkdown, String coverLetterMarkdown) {
    }
}
