package com.nkomalwar.jobsearch.common.llm;

import java.util.Optional;

/**
 * Optional capability an LLM port adapter can expose to report the token usage of its most
 * recent call. Kept separate from the {@link LlmAnalyst}/{@link ResumeWriter} ports so those
 * stay pure domain contracts — a caller that only cares about the result never sees usage.
 *
 * <p>Provider-backed adapters (Spring AI) capture usage from the model response and return it
 * here; deterministic fake adapters return {@link Optional#empty()}. The value reflects the
 * calling thread's last invocation, so read it immediately after the port call, on the same
 * thread.</p>
 */
public interface UsageAware {

    /** Usage of the most recent call on the current thread, if the adapter tracks it. */
    Optional<LlmUsage> lastUsage();
}
