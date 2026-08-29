package com.nkomalwar.jobsearch.common.llm;

import com.nkomalwar.jobsearch.common.domain.AnalysisResult;
import com.nkomalwar.jobsearch.common.domain.Job;

/**
 * Domain port for the "analyze and score a job" capability.
 *
 * <p>The analysis agent depends on this interface, not on Spring AI. The concrete adapter
 * ({@code SpringAiLlmAnalyst}, wrapping a {@code ChatClient}) lives in the analysis-agent
 * module. Swapping the LLM provider (Anthropic / OpenAI / Ollama) is a Spring profile +
 * property change behind this port — no domain code changes. This is the hexagonal seam
 * that realizes the "provider-abstracted" requirement.</p>
 */
public interface LlmAnalyst {

    /**
     * Score a job against the candidate profile.
     *
     * @param job     the canonical job to evaluate
     * @param profile the candidate's context / master resume
     * @return the structured analysis (fit scores, missing skills, priority, rationale)
     */
    AnalysisResult analyze(Job job, CandidateProfile profile);
}
