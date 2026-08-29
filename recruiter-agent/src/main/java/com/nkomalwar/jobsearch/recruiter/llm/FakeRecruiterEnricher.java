package com.nkomalwar.jobsearch.recruiter.llm;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Contact;
import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.llm.CandidateProfile;
import com.nkomalwar.jobsearch.common.llm.RecruiterEnricher;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Deterministic, no-network {@link RecruiterEnricher} for the default profile.
 *
 * <p>Derives plausible role-based leads (a hiring manager and a technical recruiter) from the
 * company + title, each with a LinkedIn <em>search</em> URL to start from — never a fabricated
 * profile or email. Lets the whole pipeline and the M5 UI exercise the contacts feature with no
 * LLM runtime and no API key. Confidence is higher for a stronger analysis fit, so the UI's
 * sort order is meaningful even with the fake.</p>
 */
@Component
@Profile("!ollama & !anthropic & !openai")
public class FakeRecruiterEnricher implements RecruiterEnricher {

    @Override
    public EnrichmentResult enrich(Job job, AnalysisResult analysis, CandidateProfile profile) {
        String company = nullSafe(job.company());
        int base = Math.min(90, 45 + analysis.overallScore() / 4);

        Contact hiringManager = new Contact(
                "Engineering Hiring Manager",
                "Hiring Manager @ " + company,
                linkedInSearch(company + " engineering hiring manager"),
                null,
                base,
                "Role-based lead inferred from company + role (fake enricher, no scraping).");

        Contact recruiter = new Contact(
                "Technical Recruiter",
                "Technical Recruiter @ " + company,
                linkedInSearch(company + " technical recruiter"),
                null,
                Math.max(30, base - 15),
                "Role-based lead inferred from company (fake enricher, no scraping).");

        return new EnrichmentResult(List.of(hiringManager, recruiter));
    }

    private String linkedInSearch(String keywords) {
        return "https://www.linkedin.com/search/results/people/?keywords="
                + URLEncoder.encode(keywords, StandardCharsets.UTF_8);
    }

    private String nullSafe(String s) {
        return s == null ? "the company" : s;
    }
}
