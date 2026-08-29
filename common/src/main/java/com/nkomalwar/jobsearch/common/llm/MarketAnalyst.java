package com.nkomalwar.jobsearch.common.llm;

import com.nkomalwar.jobsearch.common.domain.Job;
import com.nkomalwar.jobsearch.common.domain.MarketSignal;

/**
 * Domain port for the "read the market signals out of this job posting" capability.
 *
 * <p>Mirrors {@link LlmAnalyst} / {@link RecruiterEnricher} / {@link NetworkingWriter}: the
 * market-intel agent depends on this port, and the Spring AI adapter lives in the
 * market-intel-agent module. Provider choice stays a configuration concern.</p>
 *
 * <p>Deliberately <b>candidate-agnostic</b> — it takes no {@link CandidateProfile}. Market Intel
 * describes the labour market, not the fit of any one person, so it needs only the posting.</p>
 */
public interface MarketAnalyst {

    /**
     * Extract the structured market signal (demanded tech, seniority, comp, remote policy) from a
     * single posting's free-text description.
     *
     * @param job the posting to read (its {@link Job#description()} carries the raw JD text)
     * @return the extracted signal (fields the model can't determine are left null / UNKNOWN)
     */
    MarketSignal analyze(Job job);
}
