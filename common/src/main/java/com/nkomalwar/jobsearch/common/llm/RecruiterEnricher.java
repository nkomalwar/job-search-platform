package com.nkomalwar.jobsearch.common.llm;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;

import java.util.List;

/**
 * Domain port for the "who should I reach out to for this role" capability.
 *
 * <p>Mirrors {@link LlmAnalyst} / {@link ResumeWriter}: the recruiter agent depends on this
 * port, and the Spring AI adapter lives in the recruiter-agent module. Provider choice stays a
 * Spring profile + property concern behind the port.</p>
 *
 * <p>Human-in-the-loop and ToS-friendly (decision D3): this suggests outreach targets from the
 * company + role context; it does not scrape a people database. The human verifies and reaches
 * out.</p>
 */
public interface RecruiterEnricher {

    /**
     * Suggest recruiter / hiring-manager leads for a scored opportunity.
     *
     * @param job      the role to find contacts for
     * @param analysis the analysis verdict (lets the agent prioritize effort on strong fits)
     * @param profile  the candidate's context (to frame a relevant outreach angle)
     * @return the suggested leads (possibly empty); never auto-contacted — for human review
     */
    EnrichmentResult enrich(Job job, AnalysisResult analysis, CandidateProfile profile);

    /**
     * The leads produced for one opportunity.
     *
     * @param contacts the suggested recruiter / hiring-manager targets (best first)
     */
    record EnrichmentResult(List<Contact> contacts) {
    }
}
