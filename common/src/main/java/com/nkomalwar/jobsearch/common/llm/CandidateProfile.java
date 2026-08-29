package com.nkomalwar.jobsearch.common.llm;

/**
 * The candidate context the LLM agents reason against.
 *
 * <p>Sourced from {@code profiles/profile_context.md} (loaded at startup by whichever
 * agent needs it). Kept as a single Markdown blob rather than structured fields: the LLM
 * consumes it as prompt context, and the human maintains it as prose. If a later
 * milestone needs structured resume data (for deterministic templating), add a separate
 * type — do not overload this one.</p>
 *
 * @param markdown the full candidate profile / master resume as Markdown
 */
public record CandidateProfile(String markdown) {
}
