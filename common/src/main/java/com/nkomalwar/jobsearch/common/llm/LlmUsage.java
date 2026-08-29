package com.nkomalwar.jobsearch.common.llm;

/**
 * Token usage for a single LLM call. Reported by provider-backed adapters so the platform can
 * attribute cost per agent run (the M4 agent-activity metrics). Deterministic/fake adapters
 * don't produce this — see {@link UsageAware}.
 *
 * @param promptTokens     tokens in the request (system + user prompt)
 * @param completionTokens tokens in the model's response
 */
public record LlmUsage(int promptTokens, int completionTokens) {

    public int totalTokens() {
        return promptTokens + completionTokens;
    }
}
